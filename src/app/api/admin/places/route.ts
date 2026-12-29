import { NextRequest, NextResponse } from "next/server";
import { Prisma } from "@prisma/client";
import { requireRole, STAFF_ROLES } from "@/lib/auth-guard";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { searchLocalPlaces } from "@/lib/local-places";

export const dynamic = "force-dynamic";

export async function GET(req: NextRequest) {
    try {
        const auth = await requireRole(STAFF_ROLES, req);
        if (!auth.ok) {
            return auth.response;
        }

        const sp = req.nextUrl.searchParams;
        const q = (sp.get("q") || "").trim().slice(0, 100);
        const district = (sp.get("district") || "").trim().slice(0, 60);
        const placeType = (sp.get("placeType") || "").trim().toUpperCase();
        const indexableParam = sp.get("indexable");
        const missingScript = sp.get("missingScript") === "1" || sp.get("missingScript") === "true";

        const rawPage = parseInt(sp.get("page") || "1", 10);
        const page = Number.isFinite(rawPage) && rawPage > 0 ? Math.min(rawPage, 5000) : 1;
        const rawLimit = parseInt(sp.get("limit") || "25", 10);
        const limit = Number.isFinite(rawLimit) ? Math.min(Math.max(rawLimit, 1), 60) : 25;
        const skip = (page - 1) * limit;

        if (!hasDatabaseUrl) {
            const local = q ? searchLocalPlaces(q, { district: district || null, limit }) : [];
            return NextResponse.json(
                {
                    places: local,
                    total: local.length,
                    page: 1,
                    limit,
                    totalPages: 1,
                    source: "local",
                },
                { headers: { "Cache-Control": "no-store" } }
            );
        }

        const andConditions: Prisma.PlaceWhereInput[] = [];
        if (district && district !== "ALL") {
            andConditions.push({ district: { equals: district, mode: "insensitive" } });
        }
        if (
            placeType &&
            ["DS_DIVISION", "TOWN", "SUBURB", "GN_DIVISION", "VILLAGE", "HAMLET", "ESTATE"].includes(placeType)
        ) {
            andConditions.push({ placeType });
        }
        if (indexableParam === "1" || indexableParam === "true") {
            andConditions.push({ indexable: true });
        } else if (indexableParam === "0" || indexableParam === "false") {
            andConditions.push({ indexable: false });
        }
        if (missingScript) {
            andConditions.push({
                OR: [
                    { nameSi: null },
                    { nameSi: "" },
                    { nameTa: null },
                    { nameTa: "" },
                ],
            });
        }
        if (q) {
            andConditions.push({
                OR: [
                    { name: { contains: q, mode: "insensitive" } },
                    { nameSi: { contains: q, mode: "insensitive" } },
                    { nameTa: { contains: q, mode: "insensitive" } },
                    { dsDivision: { contains: q, mode: "insensitive" } },
                    { district: { contains: q, mode: "insensitive" } },
                    { gnCode: { contains: q, mode: "insensitive" } },
                    { slug: { contains: q.toLowerCase(), mode: "insensitive" } },
                ],
            });
        }

        const where: Prisma.PlaceWhereInput = andConditions.length > 0 ? { AND: andConditions } : {};

        const [total, places] = await Promise.all([
            prisma.place.count({ where }),
            prisma.place.findMany({
                where,
                select: {
                    id: true,
                    slug: true,
                    name: true,
                    nameSi: true,
                    nameTa: true,
                    placeType: true,
                    gnCode: true,
                    dsDivision: true,
                    district: true,
                    province: true,
                    latitude: true,
                    longitude: true,
                    coordPrecision: true,
                    population: true,
                    indexable: true,
                    nearestOffices: true,
                    updatedAt: true,
                },
                orderBy: [{ indexable: "desc" }, { population: "desc" }, { name: "asc" }],
                skip,
                take: limit,
            }),
        ]);

        return NextResponse.json(
            {
                places,
                total,
                page,
                limit,
                totalPages: Math.max(1, Math.ceil(total / limit)),
                source: "postgres",
            },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("Admin Places GET Error:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}
