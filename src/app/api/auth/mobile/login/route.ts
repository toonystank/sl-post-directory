import { NextResponse } from "next/server";
import bcrypt from "bcrypt";
import { verifySync } from "otplib";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { mobileLoginSchema } from "@/lib/validations";
import {
    checkRateLimit,
    checkRateLimitByKey,
    getClientIp,
    rateLimitHeaders,
    rateLimiters,
} from "@/lib/rate-limiter";
import {
    consumeBackupCodeAtomically,
    decryptTotpSecret,
    encryptTotpSecret,
    isEncryptedTotpSecret,
    matchRecoveryCode,
} from "@/lib/two-factor-crypto";
import { createUserSession, parseDeviceName } from "@/lib/mobile-auth";

const DUMMY_BCRYPT_HASH = "$2b$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

export async function POST(req: Request) {
    try {
        const ipLimit = await checkRateLimit(req, rateLimiters.login);
        if (ipLimit.isRateLimited) {
            return NextResponse.json(
                { error: "Too many login attempts. Please try again later." },
                { status: 429, headers: { ...rateLimitHeaders(ipLimit), "Cache-Control": "no-store" } }
            );
        }

        if (!hasDatabaseUrl) {
            return NextResponse.json(
                { error: "Authentication service is temporarily unavailable." },
                { status: 503, headers: { "Cache-Control": "no-store" } }
            );
        }

        const body = await req.json();
        const parsed = mobileLoginSchema.safeParse(body);
        if (!parsed.success) {
            return NextResponse.json(
                { error: parsed.error.issues[0]?.message || "Invalid login request" },
                { status: 400, headers: { "Cache-Control": "no-store" } }
            );
        }

        const { password, token, deviceName, platform } = parsed.data;
        const email = parsed.data.email.trim().toLowerCase();

        const acctLimit = await checkRateLimitByKey(email, rateLimiters.loginAccount);
        if (acctLimit.isRateLimited) {
            return NextResponse.json(
                { error: "Too many login attempts for this account. Try again in 15 minutes." },
                { status: 429, headers: { ...rateLimitHeaders(acctLimit), "Cache-Control": "no-store" } }
            );
        }

        const user = await prisma.user.findFirst({
            where: { email: { equals: email, mode: "insensitive" } },
            include: {
                postOffice: {
                    select: { id: true, name: true, slug: true, postalCode: true },
                },
            },
        });

        // Constant-time bcrypt check before branching to avoid email enumeration
        const isValidPassword = await bcrypt.compare(password, user?.passwordHash ?? DUMMY_BCRYPT_HASH);
        if (!user || !isValidPassword) {
            return NextResponse.json(
                { error: "Invalid email or password" },
                { status: 401, headers: { "Cache-Control": "no-store" } }
            );
        }

        if (user.status === "SUSPENDED") {
            return NextResponse.json(
                { error: "This account has been suspended. Please contact an administrator." },
                { status: 403, headers: { "Cache-Control": "no-store" } }
            );
        }

        if (user.role === "CONTRIBUTOR" && !user.emailVerified) {
            return NextResponse.json(
                {
                    error: "Please verify your email address before signing in.",
                    code: "EMAIL_NOT_VERIFIED",
                },
                { status: 403, headers: { "Cache-Control": "no-store" } }
            );
        }

        if (user.twoFactorEnabled) {
            const cleanToken = token?.trim();
            if (!cleanToken) {
                return NextResponse.json(
                    {
                        requires2FA: true,
                        message: "Two-factor verification code required",
                    },
                    { status: 200, headers: { "Cache-Control": "no-store" } }
                );
            }

            const twoFactorLimit = await checkRateLimitByKey(user.id, rateLimiters.twoFactorAccount);
            if (twoFactorLimit.isRateLimited) {
                return NextResponse.json(
                    { error: "Too many 2FA attempts. Try again in 15 minutes." },
                    { status: 429, headers: { ...rateLimitHeaders(twoFactorLimit), "Cache-Control": "no-store" } }
                );
            }

            const matchedBackup = user.backupCodes
                ? matchRecoveryCode(user.backupCodes, cleanToken)
                : undefined;

            if (matchedBackup) {
                const consumed = await consumeBackupCodeAtomically(user.id, matchedBackup);
                if (!consumed) {
                    return NextResponse.json(
                        { error: "Invalid or already used recovery code" },
                        { status: 401, headers: { "Cache-Control": "no-store" } }
                    );
                }
            } else {
                if (!/^\d{6}$/.test(cleanToken) || !user.twoFactorSecret) {
                    return NextResponse.json(
                        { error: "Invalid 6-digit verification code" },
                        { status: 401, headers: { "Cache-Control": "no-store" } }
                    );
                }

                const plainSecret = decryptTotpSecret(user.twoFactorSecret);
                const result = verifySync({ token: cleanToken, secret: plainSecret });
                if (!result.valid) {
                    return NextResponse.json(
                        { error: "Invalid 6-digit verification code" },
                        { status: 401, headers: { "Cache-Control": "no-store" } }
                    );
                }

                if (!isEncryptedTotpSecret(user.twoFactorSecret)) {
                    void prisma.user
                        .update({
                            where: { id: user.id },
                            data: { twoFactorSecret: encryptTotpSecret(plainSecret) },
                        })
                        .catch(() => {});
                }
            }
        }

        const resolvedDevice = parseDeviceName(req.headers.get("user-agent"), platform, deviceName);
        const clientIp = getClientIp(req);
        const session = await createUserSession({
            userId: user.id,
            platform,
            deviceName: resolvedDevice,
            ipAddress: clientIp !== "unknown" ? clientIp : null,
        });

        const settings = await prisma.siteSettings.findUnique({
            where: { id: "default" },
            select: {
                mailRoutingBetaAvailable: true,
                mailRoutingSelfOptIn: true,
            },
        });

        return NextResponse.json(
            {
                success: true,
                token: session.token,
                sessionId: session.sessionId,
                expiresAt: session.expiresAt.toISOString(),
                user: {
                    id: user.id,
                    name: user.name,
                    email: user.email,
                    role: user.role,
                    status: user.status,
                    avatarUrl: user.avatarUrl,
                    bio: user.bio,
                    district: user.district,
                    phone: user.phone,
                    preferredLocale: user.preferredLocale,
                    preferredCurrency: user.preferredCurrency,
                    twoFactorEnabled: user.twoFactorEnabled,
                    emailVerified: Boolean(user.emailVerified),
                    mailRoutingBetaEnabled: Boolean(user.mailRoutingBetaEnabled),
                    mailRoutingBetaAvailable: settings?.mailRoutingBetaAvailable ?? true,
                    mailRoutingSelfOptIn: settings?.mailRoutingSelfOptIn ?? true,
                    homePostOffice: user.postOffice,
                },
            },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("Mobile Login Error:", error);
        return NextResponse.json(
            { error: "Internal Server Error" },
            { status: 500, headers: { "Cache-Control": "no-store" } }
        );
    }
}
