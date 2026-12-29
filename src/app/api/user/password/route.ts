import { prisma } from "@/lib/prisma";
import bcrypt from "bcrypt";
import { NextResponse } from "next/server";
import { checkRateLimit, rateLimiters, rateLimitHeaders } from "@/lib/rate-limiter";
import { verifySameOrigin } from "@/lib/csrf";
import { changePasswordSchema } from "@/lib/validations";
import { ALL_AUTH_ROLES, requireRole } from "@/lib/auth-guard";
import { revokeAllUserSessions } from "@/lib/mobile-auth";

export async function PUT(req: Request) {
    try {
        const csrf = verifySameOrigin(req);
        if (!csrf.ok) {
            return NextResponse.json({ error: csrf.error }, { status: 403, headers: { "Cache-Control": "no-store" } });
        }

        // Rate limit: 5 password change attempts per 15 minutes
        const rateLimit = await checkRateLimit(req, rateLimiters.password);
        if (rateLimit.isRateLimited) {
            return NextResponse.json(
                { error: "Too many attempts. Please try again later." },
                { status: 429, headers: { ...rateLimitHeaders(rateLimit), "Cache-Control": "no-store" } }
            );
        }

        const auth = await requireRole(ALL_AUTH_ROLES, req);
        if (!auth.ok) {
            return auth.response;
        }

        const body = await req.json();
        const parsed = changePasswordSchema.safeParse(body);
        if (!parsed.success) {
            return NextResponse.json(
                { error: parsed.error.issues[0]?.message || "Invalid password payload" },
                { status: 400, headers: { "Cache-Control": "no-store" } }
            );
        }

        const { currentPassword, newPassword } = parsed.data;

        const user = await prisma.user.findUnique({
            where: { id: auth.user.id }
        });

        if (!user) {
            return NextResponse.json({ error: "User not found" }, { status: 404, headers: { "Cache-Control": "no-store" } });
        }

        const isValid = await bcrypt.compare(currentPassword, user.passwordHash);
        if (!isValid) {
            return NextResponse.json({ error: "Incorrect current password" }, { status: 401, headers: { "Cache-Control": "no-store" } });
        }

        const hashedPassword = await bcrypt.hash(newPassword, 10);

        await prisma.user.update({
            where: { id: user.id },
            data: { passwordHash: hashedPassword }
        });

        // Revoke all other active sessions on password change
        await revokeAllUserSessions(user.id, auth.user.sessionId).catch(() => {});

        return NextResponse.json(
            { success: true, message: "Password updated successfully" },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("Password update error:", error);
        return NextResponse.json({ error: "Internal server error" }, { status: 500, headers: { "Cache-Control": "no-store" } });
    }
}
