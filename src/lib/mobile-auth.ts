import crypto from "node:crypto";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { getClientIp } from "@/lib/rate-limiter";

export const BEARER_TOKEN_PREFIX = "lpd_";
export const MOBILE_SESSION_TTL_DAYS = 30;
export const WEB_SESSION_TTL_DAYS = 7;

const LAST_ACTIVE_THROTTLE_MS = 5 * 60_000; // Only persist lastActiveAt every 5 minutes

export type SessionPlatform = "WEB" | "ANDROID";

export interface BearerSessionResult {
    sessionId: string;
    user: {
        id: string;
        email: string;
        name: string;
        role: string;
        status: string;
        mailRoutingBetaEnabled: boolean;
        twoFactorEnabled: boolean;
        avatarUrl: string | null;
        district: string | null;
        postOfficeId: string | null;
    };
}

export function hashOpaqueToken(rawToken: string): string {
    return crypto.createHash("sha256").update(rawToken).digest("hex");
}

export function generateOpaqueSessionToken(): { token: string; tokenHash: string } {
    const raw = crypto.randomBytes(32).toString("base64url");
    const token = `${BEARER_TOKEN_PREFIX}${raw}`;
    return { token, tokenHash: hashOpaqueToken(token) };
}

export function generatePasswordResetToken(): { token: string; tokenHash: string } {
    const token = crypto.randomBytes(32).toString("base64url");
    return { token, tokenHash: hashOpaqueToken(token) };
}

export function parseDeviceName(
    userAgent: string | null | undefined,
    platform: SessionPlatform,
    explicitDevice?: string | null
): string {
    const cleanedExplicit = explicitDevice?.trim().slice(0, 80);
    if (cleanedExplicit) {
        return cleanedExplicit;
    }

    const ua = (userAgent || "").trim();
    if (platform === "ANDROID") {
        const androidMatch = ua.match(/Android\s+([0-9.]+);\s*([^;)]+)/i);
        if (androidMatch) {
            return `${androidMatch[2].trim().slice(0, 48)} · Android ${androidMatch[1]}`;
        }
        return "Lanka Post Android App";
    }

    if (!ua) return "Web Browser";

    let browser = "Browser";
    if (/Edg\//i.test(ua)) browser = "Edge";
    else if (/OPR\/|Opera/i.test(ua)) browser = "Opera";
    else if (/Chrome\//i.test(ua) && !/Chromium/i.test(ua)) browser = "Chrome";
    else if (/Firefox\//i.test(ua)) browser = "Firefox";
    else if (/Safari\//i.test(ua) && !/Chrome\//i.test(ua)) browser = "Safari";

    let os = "Desktop";
    if (/Android/i.test(ua)) os = "Android";
    else if (/iPhone|iPad|iPod/i.test(ua)) os = "iOS";
    else if (/Windows/i.test(ua)) os = "Windows";
    else if (/Mac OS X|Macintosh/i.test(ua)) os = "macOS";
    else if (/Linux/i.test(ua)) os = "Linux";

    return `${browser} on ${os}`;
}

export function extractBearerToken(req?: Request | null): string | null {
    if (!req) return null;
    const header = req.headers.get("authorization") || req.headers.get("Authorization");
    if (!header) return null;
    const trimmed = header.trim();
    if (!trimmed.toLowerCase().startsWith("bearer ")) return null;
    const token = trimmed.slice(7).trim();
    return token.length > 0 ? token : null;
}

export function hasBearerAuthorizationHeader(req?: Request | null): boolean {
    if (!req) return false;
    const header = req.headers.get("authorization") || req.headers.get("Authorization");
    return Boolean(header && header.trim().toLowerCase().startsWith("bearer "));
}

export async function createUserSession(params: {
    userId: string;
    platform: SessionPlatform;
    deviceName: string;
    ipAddress?: string | null;
    ttlDays?: number;
}): Promise<{ sessionId: string; token: string; expiresAt: Date }> {
    const ttlDays =
        params.ttlDays ?? (params.platform === "ANDROID" ? MOBILE_SESSION_TTL_DAYS : WEB_SESSION_TTL_DAYS);
    const { token, tokenHash } = generateOpaqueSessionToken();
    const now = new Date();
    const expiresAt = new Date(now.getTime() + ttlDays * 24 * 60 * 60 * 1000);

    const [created] = await prisma.$transaction([
        prisma.userSession.create({
            data: {
                userId: params.userId,
                tokenHash,
                platform: params.platform,
                deviceName: params.deviceName.slice(0, 100),
                ipAddress: params.ipAddress?.slice(0, 64) || null,
                lastActiveAt: now,
                expiresAt,
            },
            select: { id: true, expiresAt: true },
        }),
        prisma.user.update({
            where: { id: params.userId },
            data: { lastLoginAt: now },
        }),
    ]);

    return {
        sessionId: created.id,
        token,
        expiresAt: created.expiresAt,
    };
}

export async function verifyBearerSession(req: Request): Promise<BearerSessionResult | null> {
    if (!hasDatabaseUrl) return null;

    const rawToken = extractBearerToken(req);
    if (!rawToken || !rawToken.startsWith(BEARER_TOKEN_PREFIX) || rawToken.length < 24 || rawToken.length > 200) {
        return null;
    }

    const tokenHash = hashOpaqueToken(rawToken);
    const now = new Date();

    const session = await prisma.userSession.findUnique({
        where: { tokenHash },
        include: {
            user: {
                select: {
                    id: true,
                    email: true,
                    name: true,
                    role: true,
                    status: true,
                    emailVerified: true,
                    mailRoutingBetaEnabled: true,
                    twoFactorEnabled: true,
                    avatarUrl: true,
                    district: true,
                    postOfficeId: true,
                },
            },
        },
    });

    if (!session || session.revokedAt || session.expiresAt <= now) {
        return null;
    }

    const user = session.user;
    if (!user || user.status !== "ACTIVE") {
        return null;
    }

    if (user.role === "CONTRIBUTOR" && !user.emailVerified) {
        return null;
    }

    // Opportunistic throttled touch of lastActiveAt & IP
    if (now.getTime() - session.lastActiveAt.getTime() > LAST_ACTIVE_THROTTLE_MS) {
        const ip = getClientIp(req);
        void prisma.userSession
            .update({
                where: { id: session.id },
                data: {
                    lastActiveAt: now,
                    ...(ip !== "unknown" ? { ipAddress: ip } : {}),
                },
            })
            .catch(() => {});
    }

    return {
        sessionId: session.id,
        user: {
            id: user.id,
            email: user.email,
            name: user.name,
            role: user.role,
            status: user.status,
            mailRoutingBetaEnabled: Boolean(user.mailRoutingBetaEnabled),
            twoFactorEnabled: Boolean(user.twoFactorEnabled),
            avatarUrl: user.avatarUrl,
            district: user.district,
            postOfficeId: user.postOfficeId,
        },
    };
}

export async function isWebSessionActive(sessionId: string): Promise<boolean> {
    if (!hasDatabaseUrl || !sessionId) return true;
    const session = await prisma.userSession.findUnique({
        where: { id: sessionId },
        select: { id: true, revokedAt: true, expiresAt: true, lastActiveAt: true },
    });
    if (!session) return false;
    const now = new Date();
    if (session.revokedAt || session.expiresAt <= now) return false;

    if (now.getTime() - session.lastActiveAt.getTime() > LAST_ACTIVE_THROTTLE_MS) {
        void prisma.userSession
            .update({ where: { id: session.id }, data: { lastActiveAt: now } })
            .catch(() => {});
    }
    return true;
}

export async function revokeUserSession(sessionId: string, userId?: string): Promise<boolean> {
    if (!hasDatabaseUrl) return false;
    const result = await prisma.userSession.updateMany({
        where: {
            id: sessionId,
            ...(userId ? { userId } : {}),
            revokedAt: null,
        },
        data: { revokedAt: new Date() },
    });
    return result.count > 0;
}

export async function revokeAllUserSessions(
    userId: string,
    exceptSessionId?: string
): Promise<number> {
    if (!hasDatabaseUrl) return 0;
    const result = await prisma.userSession.updateMany({
        where: {
            userId,
            revokedAt: null,
            ...(exceptSessionId ? { id: { not: exceptSessionId } } : {}),
        },
        data: { revokedAt: new Date() },
    });
    return result.count;
}
