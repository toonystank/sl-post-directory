import { NextResponse } from "next/server";
import { ALL_AUTH_ROLES, requireRole } from "@/lib/auth-guard";
import { verifySameOrigin } from "@/lib/csrf";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { profileUpdateSchema } from "@/lib/validations";
import { computeContributorProfile } from "@/lib/contributor-tiers";

export const dynamic = "force-dynamic";

export async function GET(req: Request) {
    try {
        const auth = await requireRole(ALL_AUTH_ROLES, req);
        if (!auth.ok) {
            return auth.response;
        }

        if (!hasDatabaseUrl) {
            return NextResponse.json(
                { error: "Database unavailable" },
                { status: 503, headers: { "Cache-Control": "no-store" } }
            );
        }

        const now = new Date();
        const [user, editGroups, bookmarksCount, activeSessionsCount, settings] = await Promise.all([
            prisma.user.findUnique({
                where: { id: auth.user.id },
                select: {
                    id: true,
                    name: true,
                    email: true,
                    role: true,
                    status: true,
                    avatarUrl: true,
                    bio: true,
                    district: true,
                    phone: true,
                    preferredLocale: true,
                    preferredCurrency: true,
                    emailVerified: true,
                    twoFactorEnabled: true,
                    backupCodes: true,
                    mailRoutingBetaEnabled: true,
                    lastLoginAt: true,
                    createdAt: true,
                    postOfficeId: true,
                    postOffice: {
                        select: {
                            id: true,
                            slug: true,
                            name: true,
                            postalCode: true,
                            rmsc: true,
                        },
                    },
                },
            }),
            prisma.editRequest.groupBy({
                by: ["status"],
                where: { requestedById: auth.user.id },
                _count: { _all: true },
            }),
            prisma.userBookmark.count({ where: { userId: auth.user.id } }),
            prisma.userSession.count({
                where: { userId: auth.user.id, revokedAt: null, expiresAt: { gt: now } },
            }),
            prisma.siteSettings.findUnique({
                where: { id: "default" },
                select: {
                    mailRoutingBetaAvailable: true,
                    mailRoutingSelfOptIn: true,
                },
            }),
        ]);

        if (!user) {
            return NextResponse.json(
                { error: "User not found" },
                { status: 404, headers: { "Cache-Control": "no-store" } }
            );
        }

        const statusCounts = new Map(editGroups.map((g) => [g.status, g._count._all]));
        const approvedEdits = statusCounts.get("APPROVED") ?? 0;
        const rejectedEdits = statusCounts.get("REJECTED") ?? 0;
        const pendingEdits =
            (statusCounts.get("PENDING") ?? 0) + (statusCounts.get("MORE_INFO") ?? 0);
        const totalEdits = approvedEdits + rejectedEdits + pendingEdits;

        const reputation = computeContributorProfile({
            approvedEdits,
            rejectedEdits,
            pendingEdits,
            totalEdits,
            bookmarksCount,
            twoFactorEnabled: user.twoFactorEnabled,
            emailVerified: Boolean(user.emailVerified),
            role: user.role,
        });

        return NextResponse.json(
            {
                profile: {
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
                    emailVerified: Boolean(user.emailVerified),
                    twoFactorEnabled: user.twoFactorEnabled,
                    backupCodeCount: Array.isArray(user.backupCodes) ? user.backupCodes.length : 0,
                    mailRoutingBetaEnabled: user.mailRoutingBetaEnabled,
                    mailRoutingBetaAvailable: settings?.mailRoutingBetaAvailable ?? true,
                    mailRoutingSelfOptIn: settings?.mailRoutingSelfOptIn ?? true,
                    lastLoginAt: user.lastLoginAt,
                    createdAt: user.createdAt,
                    postOfficeId: user.postOfficeId,
                    homePostOffice: user.postOffice,
                },
                stats: {
                    totalEdits,
                    approvedEdits,
                    pendingEdits,
                    rejectedEdits,
                    bookmarksCount,
                    activeSessionsCount,
                },
                reputation,
                currentSessionId: auth.user.sessionId ?? null,
            },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("User Profile GET Error:", error);
        return NextResponse.json(
            { error: "Internal Server Error" },
            { status: 500, headers: { "Cache-Control": "no-store" } }
        );
    }
}

export async function PATCH(req: Request) {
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

        if (!hasDatabaseUrl) {
            return NextResponse.json(
                { error: "Database unavailable" },
                { status: 503, headers: { "Cache-Control": "no-store" } }
            );
        }

        const body = await req.json();
        const parsed = profileUpdateSchema.safeParse(body);
        if (!parsed.success) {
            return NextResponse.json(
                { error: parsed.error.issues[0]?.message || "Invalid profile data" },
                { status: 400, headers: { "Cache-Control": "no-store" } }
            );
        }

        const data = parsed.data;
        if (data.postOfficeId) {
            const exists = await prisma.postOffice.findUnique({
                where: { id: data.postOfficeId },
                select: { id: true },
            });
            if (!exists) {
                return NextResponse.json(
                    { error: "Selected home post office was not found" },
                    { status: 400, headers: { "Cache-Control": "no-store" } }
                );
            }
        }

        const updated = await prisma.user.update({
            where: { id: auth.user.id },
            data: {
                ...(data.name !== undefined && { name: data.name }),
                ...(data.bio !== undefined && { bio: data.bio || null }),
                ...(data.district !== undefined && { district: data.district || null }),
                ...(data.phone !== undefined && { phone: data.phone || null }),
                ...(data.avatarUrl !== undefined && { avatarUrl: data.avatarUrl }),
                ...(data.postOfficeId !== undefined && { postOfficeId: data.postOfficeId || null }),
                ...(data.preferredLocale !== undefined && { preferredLocale: data.preferredLocale }),
                ...(data.preferredCurrency !== undefined && { preferredCurrency: data.preferredCurrency }),
            },
            select: {
                id: true,
                name: true,
                email: true,
                role: true,
                status: true,
                avatarUrl: true,
                bio: true,
                district: true,
                phone: true,
                preferredLocale: true,
                preferredCurrency: true,
                postOfficeId: true,
                postOffice: {
                    select: { id: true, slug: true, name: true, postalCode: true, rmsc: true },
                },
            },
        });

        return NextResponse.json(
            {
                success: true,
                profile: {
                    ...updated,
                    homePostOffice: updated.postOffice,
                },
            },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("User Profile PATCH Error:", error);
        return NextResponse.json(
            { error: "Internal Server Error" },
            { status: 500, headers: { "Cache-Control": "no-store" } }
        );
    }
}
