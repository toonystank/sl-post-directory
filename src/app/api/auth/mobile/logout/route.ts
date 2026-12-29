import { NextResponse } from "next/server";
import { ALL_AUTH_ROLES, requireRole } from "@/lib/auth-guard";
import { revokeUserSession } from "@/lib/mobile-auth";
import { verifySameOrigin } from "@/lib/csrf";

export async function POST(req: Request) {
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

        if (auth.user.sessionId) {
            await revokeUserSession(auth.user.sessionId, auth.user.id);
        }

        return NextResponse.json(
            { success: true, message: "Signed out successfully" },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("Mobile Logout Error:", error);
        return NextResponse.json(
            { error: "Internal Server Error" },
            { status: 500, headers: { "Cache-Control": "no-store" } }
        );
    }
}
