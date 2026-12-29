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
            { edits: [], photos: [], reviews: [] },
            { headers: { "Cache-Control": "no-store" } }
        );
    }

    try {
        const [edits, photos, reviews] = await Promise.all([
            prisma.editRequest.findMany({
                where: { status: { in: ["PENDING", "MORE_INFO"] } },
                include: {
                    postOffice: {
                        include: {
                            fields: { select: { name: true, value: true } },
                        },
                    },
                    requestedBy: { select: { id: true, name: true, email: true, role: true } },
                },
                orderBy: { createdAt: "desc" },
                take: 100,
            }),
            prisma.communityPhoto.findMany({
                where: { status: "PENDING" },
                include: {
                    postOffice: { select: { id: true, name: true, postalCode: true, slug: true } },
                },
                orderBy: { createdAt: "desc" },
                take: 100,
            }),
            prisma.review.findMany({
                where: { status: "PENDING" },
                include: {
                    postOffice: { select: { id: true, name: true, postalCode: true, slug: true } },
                },
                orderBy: { createdAt: "desc" },
                take: 100,
            }),
        ]);

        return NextResponse.json(
            { edits, photos, reviews },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("Admin Queue API Error:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}
