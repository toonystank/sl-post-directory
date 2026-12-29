import { NextRequest, NextResponse } from "next/server";
import { Prisma } from "@prisma/client";
import { ALL_AUTH_ROLES, requireRole } from "@/lib/auth-guard";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";

export const dynamic = "force-dynamic";

export async function GET(req: NextRequest) {
    try {
        const auth = await requireRole(ALL_AUTH_ROLES, req);
        if (!auth.ok) {
            return auth.response;
        }

        if (!hasDatabaseUrl) {
            return NextResponse.json({ contributions: [], total: 0 }, { headers: { "Cache-Control": "no-store" } });
        }

        const sp = req.nextUrl.searchParams;
        const status = (sp.get("status") || "ALL").trim().toUpperCase();
        const rawLimit = parseInt(sp.get("limit") || "50", 10);
        const limit = Number.isFinite(rawLimit) ? Math.min(Math.max(rawLimit, 1), 100) : 50;

        const where: Prisma.EditRequestWhereInput = {
            requestedById: auth.user.id,
        };
        if (["PENDING", "MORE_INFO", "APPROVED", "REJECTED"].includes(status)) {
            where.status = status;
        }

        const [total, contributions] = await Promise.all([
            prisma.editRequest.count({ where }),
            prisma.editRequest.findMany({
                where,
                include: {
                    postOffice: {
                        select: { id: true, slug: true, name: true, postalCode: true },
                    },
                },
                orderBy: { createdAt: "desc" },
                take: limit,
            }),
        ]);

        return NextResponse.json(
            { contributions, total },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("User Contributions GET Error:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}
