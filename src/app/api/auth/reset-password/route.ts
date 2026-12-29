import { NextResponse } from "next/server";
import bcrypt from "bcrypt";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { verifySameOrigin } from "@/lib/csrf";
import { resetPasswordSchema } from "@/lib/validations";
import { checkRateLimit, rateLimitHeaders, rateLimiters } from "@/lib/rate-limiter";
import { hashOpaqueToken } from "@/lib/mobile-auth";

export async function POST(req: Request) {
    try {
        const csrf = verifySameOrigin(req);
        if (!csrf.ok) {
            return NextResponse.json(
                { error: csrf.error },
                { status: 403, headers: { "Cache-Control": "no-store" } }
            );
        }

        const rateLimit = await checkRateLimit(req, rateLimiters.resetPassword);
        if (rateLimit.isRateLimited) {
            return NextResponse.json(
                { error: "Too many attempts. Please try again later." },
                { status: 429, headers: { ...rateLimitHeaders(rateLimit), "Cache-Control": "no-store" } }
            );
        }

        if (!hasDatabaseUrl) {
            return NextResponse.json(
                { error: "Password reset service is unavailable." },
                { status: 503, headers: { "Cache-Control": "no-store" } }
            );
        }

        const body = await req.json();
        const parsed = resetPasswordSchema.safeParse(body);
        if (!parsed.success) {
            return NextResponse.json(
                { error: parsed.error.issues[0]?.message || "Invalid reset request" },
                { status: 400, headers: { "Cache-Control": "no-store" } }
            );
        }

        const { token, newPassword } = parsed.data;
        const tokenHash = hashOpaqueToken(token);
        const now = new Date();

        const record = await prisma.passwordResetToken.findUnique({
            where: { tokenHash },
            include: {
                user: { select: { id: true, status: true } },
            },
        });

        if (!record || record.usedAt || record.expiresAt <= now || record.user.status !== "ACTIVE") {
            return NextResponse.json(
                { error: "This password reset link is invalid or has expired." },
                { status: 400, headers: { "Cache-Control": "no-store" } }
            );
        }

        const passwordHash = await bcrypt.hash(newPassword, 10);

        const applied = await prisma.$transaction(async (tx) => {
            // Atomically claim the token so it can never be reused concurrently
            const claimed = await tx.passwordResetToken.updateMany({
                where: { id: record.id, usedAt: null },
                data: { usedAt: now },
            });
            if (claimed.count !== 1) return false;

            await tx.user.update({
                where: { id: record.userId },
                data: { passwordHash },
            });

            // Revoke all active Web & Android sessions on password reset
            await tx.userSession.updateMany({
                where: { userId: record.userId, revokedAt: null },
                data: { revokedAt: now },
            });

            await tx.actionLog.create({
                data: {
                    userId: record.userId,
                    action: "PASSWORD_RESET_COMPLETED",
                    details: JSON.stringify({ via: "reset_token" }),
                },
            });

            return true;
        });

        if (!applied) {
            return NextResponse.json(
                { error: "This password reset link has already been used." },
                { status: 400, headers: { "Cache-Control": "no-store" } }
            );
        }

        return NextResponse.json(
            { success: true, message: "Your password has been reset. You can now sign in." },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("Reset Password Error:", error);
        return NextResponse.json(
            { error: "Internal Server Error" },
            { status: 500, headers: { "Cache-Control": "no-store" } }
        );
    }
}
