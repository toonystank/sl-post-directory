import { prisma, hasDatabaseUrl } from "@/lib/prisma";
import { computeContributorProfile } from "@/lib/contributor-tiers";
import type {
    BookmarkItem,
    ContributionItem,
    ProfileHubData,
    SessionItem,
} from "@/components/profile/ProfileHubClient";

export async function loadProfileHubServerData(userId: string, currentSessionId?: string) {
    if (!hasDatabaseUrl) return null;

    const now = new Date();
    const [user, settings, bookmarks, sessions, contributions, editGroups] = await Promise.all([
        prisma.user.findUnique({
            where: { id: userId },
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
                    select: { id: true, slug: true, name: true, postalCode: true, rmsc: true },
                },
            },
        }),
        prisma.siteSettings.findUnique({
            where: { id: "default" },
            select: { mailRoutingBetaAvailable: true, mailRoutingSelfOptIn: true },
        }),
        prisma.userBookmark.findMany({
            where: { userId },
            orderBy: { createdAt: "desc" },
            take: 100,
        }),
        prisma.userSession.findMany({
            where: { userId, revokedAt: null, expiresAt: { gt: now } },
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
            take: 30,
        }),
        prisma.editRequest.findMany({
            where: { requestedById: userId },
            include: {
                postOffice: {
                    select: { id: true, slug: true, name: true, postalCode: true },
                },
            },
            orderBy: { createdAt: "desc" },
            take: 50,
        }),
        prisma.editRequest.groupBy({
            by: ["status"],
            where: { requestedById: userId },
            _count: { _all: true },
        }),
    ]);

    if (!user) return null;

    const statusCounts = new Map(editGroups.map((g) => [g.status, g._count._all]));
    const approvedEdits = statusCounts.get("APPROVED") ?? 0;
    const rejectedEdits = statusCounts.get("REJECTED") ?? 0;
    const pendingEdits = (statusCounts.get("PENDING") ?? 0) + (statusCounts.get("MORE_INFO") ?? 0);
    const totalEdits = approvedEdits + rejectedEdits + pendingEdits;

    const reputation = computeContributorProfile({
        approvedEdits,
        rejectedEdits,
        pendingEdits,
        totalEdits,
        bookmarksCount: bookmarks.length,
        twoFactorEnabled: user.twoFactorEnabled,
        emailVerified: Boolean(user.emailVerified),
        role: user.role,
    });

    const profile: ProfileHubData = {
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
        backupCodeCount: user.backupCodes.length,
        mailRoutingBetaEnabled: user.mailRoutingBetaEnabled,
        mailRoutingBetaAvailable: settings?.mailRoutingBetaAvailable ?? true,
        mailRoutingSelfOptIn: settings?.mailRoutingSelfOptIn ?? true,
        lastLoginAt: user.lastLoginAt?.toISOString() ?? null,
        createdAt: user.createdAt.toISOString(),
        postOfficeId: user.postOfficeId,
        homePostOffice: user.postOffice,
    };

    const mappedBookmarks: BookmarkItem[] = bookmarks.map((b) => ({
        ...b,
        createdAt: b.createdAt.toISOString(),
    }));

    const mappedSessions: SessionItem[] = sessions.map((s) => ({
        ...s,
        lastActiveAt: s.lastActiveAt.toISOString(),
        createdAt: s.createdAt.toISOString(),
        expiresAt: s.expiresAt.toISOString(),
        isCurrent: Boolean(currentSessionId && s.id === currentSessionId),
    }));

    const mappedContributions: ContributionItem[] = contributions.map((c) => ({
        id: c.id,
        type: c.type,
        status: c.status,
        reason: c.reason,
        moderatorNote: c.moderatorNote,
        changes: c.changes,
        createdAt: c.createdAt.toISOString(),
        postOffice: c.postOffice,
    }));

    return {
        profile,
        stats: {
            totalEdits,
            approvedEdits,
            pendingEdits,
            rejectedEdits,
            bookmarksCount: bookmarks.length,
            activeSessionsCount: sessions.length,
        },
        reputation,
        bookmarks: mappedBookmarks,
        sessions: mappedSessions,
        contributions: mappedContributions,
    };
}
