import { NextResponse } from "next/server";
import { revalidatePath } from "next/cache";
import { ADMIN_ROLES, requireRole, STAFF_ROLES } from "@/lib/auth-guard";
import { verifySameOrigin } from "@/lib/csrf";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { adminPlaceUpdateSchema } from "@/lib/validations";
import { toSriLankanPhonetic, toSriLankanPhoneticLoose } from "@/lib/office-search";
import { recomputeSinglePlaceNearestOfficesInDb } from "@/lib/places-db";

export const dynamic = "force-dynamic";

function revalidatePlacePages(slug: string) {
    revalidatePath(`/place/${slug}`);
    revalidatePath(`/si/place/${slug}`);
    revalidatePath(`/ta/place/${slug}`);
}

export async function GET(req: Request, { params }: { params: Promise<{ slug: string }> }) {
    try {
        const auth = await requireRole(STAFF_ROLES, req);
        if (!auth.ok) return auth.response;

        if (!hasDatabaseUrl) {
            return NextResponse.json({ error: "Database unavailable" }, { status: 503 });
        }

        const { slug } = await params;
        const place = await prisma.place.findUnique({ where: { slug } });
        if (!place) {
            return NextResponse.json({ error: "Place not found" }, { status: 404 });
        }

        return NextResponse.json({ place }, { headers: { "Cache-Control": "no-store" } });
    } catch (error) {
        console.error("Admin Place GET Error:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}

export async function PATCH(req: Request, { params }: { params: Promise<{ slug: string }> }) {
    try {
        const csrf = verifySameOrigin(req);
        if (!csrf.ok) {
            return NextResponse.json({ error: csrf.error }, { status: 403 });
        }

        const auth = await requireRole(ADMIN_ROLES, req);
        if (!auth.ok) return auth.response;

        if (!hasDatabaseUrl) {
            return NextResponse.json({ error: "Database unavailable" }, { status: 503 });
        }

        const { slug } = await params;
        const existing = await prisma.place.findUnique({ where: { slug } });
        if (!existing) {
            return NextResponse.json({ error: "Place not found" }, { status: 404 });
        }

        const body = await req.json();
        const parsed = adminPlaceUpdateSchema.safeParse(body);
        if (!parsed.success) {
            return NextResponse.json(
                { error: parsed.error.issues[0]?.message || "Invalid place update payload" },
                { status: 400 }
            );
        }

        const data = parsed.data;
        const nextName = data.name ?? existing.name;
        const nextLat = data.latitude ?? existing.latitude;
        const nextLon = data.longitude ?? existing.longitude;
        const coordsChanged =
            (data.latitude !== undefined && data.latitude !== existing.latitude) ||
            (data.longitude !== undefined && data.longitude !== existing.longitude);

        const updated = await prisma.place.update({
            where: { id: existing.id },
            data: {
                ...(data.name !== undefined && {
                    name: nextName,
                    phoneticStrict: toSriLankanPhonetic(nextName),
                    phoneticLoose: toSriLankanPhoneticLoose(nextName),
                }),
                ...(data.nameSi !== undefined && { nameSi: data.nameSi || null }),
                ...(data.nameTa !== undefined && { nameTa: data.nameTa || null }),
                ...(data.dsDivision !== undefined && { dsDivision: data.dsDivision }),
                ...(data.district !== undefined && { district: data.district }),
                ...(data.province !== undefined && { province: data.province }),
                ...(data.placeType !== undefined && { placeType: data.placeType }),
                ...(data.latitude !== undefined && { latitude: data.latitude }),
                ...(data.longitude !== undefined && { longitude: data.longitude }),
                ...(data.coordPrecision !== undefined && { coordPrecision: data.coordPrecision }),
                ...(data.population !== undefined && { population: data.population }),
                ...(data.indexable !== undefined && { indexable: data.indexable }),
            },
        });

        let nearestOffices = updated.nearestOffices;
        if (coordsChanged || data.recomputeNearest) {
            nearestOffices = JSON.parse(
                JSON.stringify(
                    await recomputeSinglePlaceNearestOfficesInDb(existing.id, nextLat, nextLon)
                )
            );
        }

        await prisma.actionLog.create({
            data: {
                userId: auth.user.id,
                action: "UPDATED_PLACE",
                details: JSON.stringify({
                    placeId: existing.id,
                    slug: existing.slug,
                    name: updated.name,
                    coordsChanged,
                    recomputed: Boolean(coordsChanged || data.recomputeNearest),
                }),
            },
        });

        revalidatePlacePages(existing.slug);

        return NextResponse.json(
            {
                success: true,
                place: { ...updated, nearestOffices },
            },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("Admin Place PATCH Error:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}

export async function POST(req: Request, { params }: { params: Promise<{ slug: string }> }) {
    try {
        const csrf = verifySameOrigin(req);
        if (!csrf.ok) {
            return NextResponse.json({ error: csrf.error }, { status: 403 });
        }

        const auth = await requireRole(STAFF_ROLES, req);
        if (!auth.ok) return auth.response;

        if (!hasDatabaseUrl) {
            return NextResponse.json({ error: "Database unavailable" }, { status: 503 });
        }

        const { slug } = await params;
        const existing = await prisma.place.findUnique({ where: { slug } });
        if (!existing) {
            return NextResponse.json({ error: "Place not found" }, { status: 404 });
        }

        const nearestOffices = await recomputeSinglePlaceNearestOfficesInDb(
            existing.id,
            existing.latitude,
            existing.longitude
        );

        await prisma.actionLog.create({
            data: {
                userId: auth.user.id,
                action: "RECOMPUTED_PLACE_NEAREST",
                details: JSON.stringify({
                    placeId: existing.id,
                    slug: existing.slug,
                    nearestCount: nearestOffices.length,
                }),
            },
        });

        revalidatePlacePages(existing.slug);

        return NextResponse.json(
            { success: true, nearestOffices },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("Admin Place Recompute Error:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}
