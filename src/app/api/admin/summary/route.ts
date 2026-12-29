import { NextResponse } from "next/server";
import { requireRole, STAFF_ROLES } from "@/lib/auth-guard";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";

export const dynamic = "force-dynamic";

export async function GET(req: Request) {
    const auth = await requireRole(STAFF_ROLES, req);
    if (!auth.ok) {
        return auth.response;
    }

    if (!hasDatabaseUrl) {
        return NextResponse.json(
            {
                stats: {
                    totalOffices: 0,
                    verifiedGpsCount: 0,
                    needsPinCount: 0,
                    totalPlaces: 0,
                    indexablePlaces: 0,
                    pendingEdits: 0,
                    pendingPhotos: 0,
                    pendingReviews: 0,
                    publishedNews: 0,
                    totalUsers: 0,
                    contributorCount: 0,
                    twoFactorCount: 0,
                    twoFactorAdoptionPct: 0,
                    activeSessionsCount: 0,
                },
                priorityEdits: [],
                pendingPhotosList: [],
                recentActivity: [],
            },
            { headers: { "Cache-Control": "no-store" } }
        );
    }

    try {
        const now = new Date();
        const [
            totalOffices,
            needsPinCount,
            totalPlaces,
            indexablePlaces,
            pendingEdits,
            pendingPhotos,
            pendingReviews,
            publishedNews,
            totalUsers,
            contributorCount,
            twoFactorCount,
            activeSessionsCount,
            priorityEdits,
            pendingPhotosList,
            recentActivity,
        ] = await Promise.all([
            prisma.postOffice.count(),
            prisma.postOffice.count({
                where: {
                    OR: [
                        { latitude: null },
                        { longitude: null },
                        { coordPrecision: { in: ["APPROX_CONTROLLING", "MISSING"] } },
                    ],
                },
            }),
            prisma.place.count(),
            prisma.place.count({ where: { indexable: true } }),
            prisma.editRequest.count({ where: { status: { in: ["PENDING", "MORE_INFO"] } } }),
            prisma.communityPhoto.count({ where: { status: "PENDING" } }),
            prisma.review.count({ where: { status: "PENDING" } }),
            prisma.blogPost.count({ where: { published: true } }),
            prisma.user.count(),
            prisma.user.count({ where: { role: "CONTRIBUTOR" } }),
            prisma.user.count({ where: { twoFactorEnabled: true } }),
            prisma.userSession.count({ where: { revokedAt: null, expiresAt: { gt: now } } }),
            prisma.editRequest.findMany({
                where: { status: { in: ["PENDING", "MORE_INFO"] } },
                include: {
                    postOffice: {
                        select: {
                            id: true,
                            slug: true,
                            name: true,
                            postalCode: true,
                            fields: { select: { name: true, value: true } },
                        },
                    },
                    requestedBy: { select: { name: true, email: true } },
                },
                orderBy: { createdAt: "desc" },
                take: 8,
            }),
            prisma.communityPhoto.findMany({
                where: { status: "PENDING" },
                include: {
                    postOffice: { select: { name: true, postalCode: true, slug: true } },
                },
                orderBy: { createdAt: "desc" },
                take: 6,
            }),
            prisma.actionLog.findMany({
                orderBy: { createdAt: "desc" },
                take: 10,
                include: {
                    user: { select: { name: true, email: true, role: true } },
                },
            }),
        ]);

        const verifiedGpsCount = Math.max(0, totalOffices - needsPinCount);
        const twoFactorAdoptionPct =
            totalUsers > 0 ? Math.round((twoFactorCount / totalUsers) * 100) : 0;

        return NextResponse.json(
            {
                stats: {
                    totalOffices,
                    verifiedGpsCount,
                    needsPinCount,
                    totalPlaces,
                    indexablePlaces,
                    pendingEdits,
                    pendingPhotos,
                    pendingReviews,
                    publishedNews,
                    totalUsers,
                    contributorCount,
                    twoFactorCount,
                    twoFactorAdoptionPct,
                    activeSessionsCount,
                },
                priorityEdits,
                pendingPhotosList,
                recentActivity,
            },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("Admin Summary API Error:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}
