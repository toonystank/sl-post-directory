import { NextRequest, NextResponse } from "next/server";
import { ALL_AUTH_ROLES, requireRole } from "@/lib/auth-guard";
import { verifySameOrigin } from "@/lib/csrf";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { revokeAllUserSessions, revokeUserSession } from "@/lib/mobile-auth";

export const dynamic = "force-dynamic";

export async function GET(req: NextRequest) {
    try {
        const auth = await requireRole(ALL_AUTH_ROLES, req);
        if (!auth.ok) {
            return auth.response;
        }

        if (!hasDatabaseUrl) {
            return NextResponse.json({ sessions: [] }, { headers: { "Cache-Control": "no-store" } });
        }

        const now = new Date();
        const rows = await prisma.userSession.findMany({
            where: {
                userId: auth.user.id,
                revokedAt: null,
                expiresAt: { gt: now },
            },
            select: {
                id: true,
                platform: true,
                deviceName: true,
                ipAddress: true,
                lastActiveAt: true,
                createdAt: true,
                expiresAt: true,
            },
            orderBy: { lastActiveAt: "desc" },
            take: 50,
        });

        const sessions = rows.map((row) => ({
            ...row,
            isCurrent: Boolean(auth.user.sessionId && row.id === auth.user.sessionId),
        }));

        return NextResponse.json({ sessions }, { headers: { "Cache-Control": "no-store" } });
    } catch (error) {
        console.error("User Sessions GET Error:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}

export async function DELETE(req: NextRequest) {
    try {
        const csrf = verifySameOrigin(req);
        if (!csrf.ok) {
            return NextResponse.json(
                { error: csrf.error },
                { status: 403, headers: { "Cache-Control": "no-store" } }
            );
        }

        const auth = await requireRole(ALL_AUTH_ROLES, req);
        if (!auth.ok) {
            return auth.response;
        }

        const sp = req.nextUrl.searchParams;
        const allOthers = sp.get("allOthers") === "1" || sp.get("allOthers") === "true";
        const sessionId = sp.get("id")?.trim();

        if (allOthers) {
            const count = await revokeAllUserSessions(auth.user.id, auth.user.sessionId);
            return NextResponse.json(
                { success: true, revokedCount: count, message: `Signed out ${count} other device(s)` },
                { headers: { "Cache-Control": "no-store" } }
            );
        }

        if (!sessionId) {
            return NextResponse.json(
                { error: "Session id or allOthers=1 is required" },
                { status: 400, headers: { "Cache-Control": "no-store" } }
            );
        }

        const revoked = await revokeUserSession(sessionId, auth.user.id);
        if (!revoked) {
            return NextResponse.json(
                { error: "Active session not found" },
                { status: 404, headers: { "Cache-Control": "no-store" } }
            );
        }

        return NextResponse.json(
            { success: true, message: "Device signed out" },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("User Sessions DELETE Error:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}
