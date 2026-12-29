import { NextRequest, NextResponse } from "next/server";
import { Prisma } from "@prisma/client";
import { requireRole, STAFF_ROLES } from "@/lib/auth-guard";
import { prisma } from "@/lib/prisma";

export const dynamic = "force-dynamic";

export async function GET(request: NextRequest) {
    try {
        const auth = await requireRole(STAFF_ROLES, request);
        if (!auth.ok) {
            return auth.response;
        }

        const searchParams = request.nextUrl.searchParams;
        const cursor = searchParams.get("cursor") || undefined;
        const actionFilter = (searchParams.get("action") || "").trim();
        const q = (searchParams.get("q") || "").trim().slice(0, 100);
        let limit = parseInt(searchParams.get("limit") || "50", 10);
        if (isNaN(limit)) limit = 50;
        limit = Math.min(Math.max(limit, 1), 100);

        const where: Prisma.ActionLogWhereInput = {};
        if (actionFilter && actionFilter !== "ALL") {
            where.action = actionFilter;
        }
        if (q) {
            where.OR = [
                { action: { contains: q, mode: "insensitive" } },
                { details: { contains: q, mode: "insensitive" } },
                { user: { name: { contains: q, mode: "insensitive" } } },
                { user: { email: { contains: q, mode: "insensitive" } } },
            ];
        }

        const logs = await prisma.actionLog.findMany({
            where,
            orderBy: { createdAt: "desc" },
            include: {
                user: {
                    select: { name: true, email: true, role: true },
                },
            },
            take: limit + 1,
            ...(cursor ? { cursor: { id: cursor }, skip: 1 } : {}),
        });

        const hasMore = logs.length > limit;
        const results = hasMore ? logs.slice(0, limit) : logs;
        const nextCursor = hasMore ? results[results.length - 1]?.id : undefined;

        return NextResponse.json(
            { logs: results, nextCursor },
            { status: 200, headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("Error fetching activity logs:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}
