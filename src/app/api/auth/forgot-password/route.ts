import { NextResponse } from "next/server";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { verifySameOrigin } from "@/lib/csrf";
import { forgotPasswordSchema } from "@/lib/validations";
import {
    checkRateLimit,
    checkRateLimitByKey,
    rateLimitHeaders,
    rateLimiters,
} from "@/lib/rate-limiter";
import { verifyTurnstile } from "@/lib/turnstile";
import { generatePasswordResetToken } from "@/lib/mobile-auth";
import { sendPasswordResetEmail } from "@/lib/email";

const NEUTRAL_RESPONSE =
    "If an active account exists for that email, a password reset link has been sent.";

export async function POST(req: Request) {
    try {
        const csrf = verifySameOrigin(req);
        if (!csrf.ok) {
            return NextResponse.json(
                { error: csrf.error },
                { status: 403, headers: { "Cache-Control": "no-store" } }
            );
        }

        const ipLimit = await checkRateLimit(req, rateLimiters.forgotPassword);
        if (ipLimit.isRateLimited) {
            return NextResponse.json(
                { error: "Too many password reset requests. Please try again later." },
                { status: 429, headers: { ...rateLimitHeaders(ipLimit), "Cache-Control": "no-store" } }
            );
        }

        if (!hasDatabaseUrl) {
            return NextResponse.json(
                { error: "Password recovery is temporarily unavailable." },
                { status: 503, headers: { "Cache-Control": "no-store" } }
            );
        }

        const body = await req.json();
        const parsed = forgotPasswordSchema.safeParse(body);
        if (!parsed.success) {
            return NextResponse.json(
                { error: parsed.error.issues[0]?.message || "Please enter a valid email address" },
                { status: 400, headers: { "Cache-Control": "no-store" } }
            );
        }

        // Verify Turnstile when browser requests include origin; native Android calls have no Origin
        if (req.headers.get("origin")) {
            const captcha = await verifyTurnstile(parsed.data.turnstileToken);
            if (!captcha.ok) {
                return NextResponse.json(
                    { error: captcha.error },
                    { status: captcha.status, headers: { "Cache-Control": "no-store" } }
                );
            }
        }

        const email = parsed.data.email.trim().toLowerCase();
        const acctLimit = await checkRateLimitByKey(email, rateLimiters.forgotPasswordAccount);
        if (acctLimit.isRateLimited) {
            return NextResponse.json(
                { success: true, message: NEUTRAL_RESPONSE },
                { headers: { "Cache-Control": "no-store" } }
            );
        }

        const user = await prisma.user.findFirst({
            where: { email: { equals: email, mode: "insensitive" } },
            select: { id: true, name: true, email: true, status: true },
        });

        if (user && user.status === "ACTIVE") {
            const { token, tokenHash } = generatePasswordResetToken();
            const expiresAt = new Date(Date.now() + 60 * 60 * 1000); // 1 hour

            await prisma.$transaction([
                // Invalidate any previous unused reset tokens for this user
                prisma.passwordResetToken.updateMany({
                    where: { userId: user.id, usedAt: null },
                    data: { usedAt: new Date() },
                }),
                prisma.passwordResetToken.create({
                    data: {
                        userId: user.id,
                        tokenHash,
                        expiresAt,
                    },
                }),
            ]);

            await sendPasswordResetEmail(user.email, user.name, token);
        }

        return NextResponse.json(
            { success: true, message: NEUTRAL_RESPONSE },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("Forgot Password Error:", error);
        return NextResponse.json(
            { error: "Internal Server Error" },
            { status: 500, headers: { "Cache-Control": "no-store" } }
        );
    }
}
