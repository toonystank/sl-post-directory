import { NextRequest, NextResponse } from "next/server";
import { getPlaceBySlug, searchPlaces } from "@/lib/places-db";

const CACHE_CONTROL = "public, max-age=3600, s-maxage=86400, stale-while-revalidate=604800";

export async function GET(
    _request: NextRequest,
    { params }: { params: Promise<{ slug: string }> }
) {
    const { slug } = await params;
    const clean = (slug || "").trim().slice(0, 140);
    if (!clean) {
        return NextResponse.json({ error: "Missing place slug" }, { status: 400 });
    }

    const place = await getPlaceBySlug(clean);
    if (!place) {
        return NextResponse.json({ error: "Place not found" }, { status: 404 });
    }

    // Fetch homonym alternates in other districts so switching districts is 1 tap
    const siblings = await searchPlaces(place.name, { limit: 10 });
    const alternates = siblings.places
        .filter((p) => p.slug !== place.slug && p.phoneticStrict === place.phoneticStrict)
        .slice(0, 6)
        .map((a) => {
            const top = a.nearestOffices?.[0];
            const delivery =
                a.nearestOffices?.find((o) => o.roles.includes("nearest_delivery")) ?? top;
            return {
                slug: a.slug,
                name: a.name,
                nameSi: a.nameSi ?? null,
                nameTa: a.nameTa ?? null,
                placeType: a.placeType,
                dsDivision: a.dsDivision,
                district: a.district,
                province: a.province,
                nearestPostalCode: delivery?.postalCode || top?.postalCode || undefined,
                nearestOfficeName: top?.name || undefined,
                nearestDistanceKm: top?.distanceKm,
            };
        });

    return NextResponse.json(
        { place, alternates },
        { status: 200, headers: { "Cache-Control": CACHE_CONTROL } }
    );
}
