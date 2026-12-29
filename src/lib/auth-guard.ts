import { NextResponse } from "next/server";
import { getServerSession } from "next-auth";
import { authOptions } from "@/app/api/auth/[...nextauth]/options";
import { hasBearerAuthorizationHeader, verifyBearerSession } from "@/lib/mobile-auth";

export const ALL_AUTH_ROLES = ["CONTRIBUTOR", "MODERATOR", "ADMIN", "SUPER_ADMIN"] as const;
export const STAFF_ROLES = ["MODERATOR", "ADMIN", "SUPER_ADMIN"] as const;
export const ADMIN_ROLES = ["ADMIN", "SUPER_ADMIN"] as const;

export interface VerifiedSessionUser {
    id: string;
    email: string;
    name?: string | null;
    role: string;
    sessionId?: string;
    authMethod: "cookie" | "bearer";
}

function unauthorizedResponse() {
    return NextResponse.json(
        { error: "Unauthorized" },
        { status: 401, headers: { "Cache-Control": "no-store" } }
    );
}

function forbiddenResponse() {
    return NextResponse.json(
        { error: "Forbidden" },
        { status: 403, headers: { "Cache-Control": "no-store" } }
    );
}

/**
 * Retrieves the authenticated caller from either:
 * 1) `Authorization: Bearer lpd_...` (Native Android / API sessions backed by UserSession)
 * 2) NextAuth server session cookie (Web browser)
 *
 * Enforces allowedRoles, active status, and returns uniform 401/403 responses.
 */
export async function requireRole(
    allowedRoles: readonly string[],
    req?: Request
): Promise<
    | { ok: true; user: VerifiedSessionUser }
    | { ok: false; response: NextResponse }
> {
    // 1. Explicit Bearer auth path (fail closed if invalid/revoked — never fall back to cookie)
    if (hasBearerAuthorizationHeader(req)) {
        const bearer = req ? await verifyBearerSession(req) : null;
        if (!bearer) {
            return { ok: false, response: unauthorizedResponse() };
        }
        if (!allowedRoles.includes(bearer.user.role)) {
            return { ok: false, response: forbiddenResponse() };
        }
        return {
            ok: true,
            user: {
                id: bearer.user.id,
                email: bearer.user.email,
                name: bearer.user.name,
                role: bearer.user.role,
                sessionId: bearer.sessionId,
                authMethod: "bearer",
            },
        };
    }

    // 2. Web NextAuth cookie session path
    const session = await getServerSession(authOptions);
    const user = session?.user as
        | {
              id?: unknown;
              email?: unknown;
              name?: string | null;
              role?: unknown;
              sessionId?: unknown;
          }
        | undefined;

    if (
        !session ||
        !user ||
        typeof user.id !== "string" ||
        !user.id ||
        typeof user.email !== "string" ||
        !user.email ||
        typeof user.role !== "string" ||
        !user.role
    ) {
        return { ok: false, response: unauthorizedResponse() };
    }

    if (!allowedRoles.includes(user.role)) {
        return { ok: false, response: forbiddenResponse() };
    }

    return {
        ok: true,
        user: {
            id: user.id,
            email: user.email,
            name: user.name,
            role: user.role,
            sessionId: typeof user.sessionId === "string" ? user.sessionId : undefined,
            authMethod: "cookie",
        },
    };
}
