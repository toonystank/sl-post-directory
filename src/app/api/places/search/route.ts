import { NextRequest, NextResponse } from "next/server";
import { searchPlaces } from "@/lib/places-db";
import { resolveEffectivePostalCode } from "@/lib/geo-nearest";
import type { PlaceFallbackPayload, PlaceSummary } from "@/components/directory/types";
import type { SriLankaPlaceRecord } from "@/lib/place-search";

const CACHE_CONTROL = "public, max-age=300, s-maxage=86400, stale-while-revalidate=604800";

function toPlaceSummary(p: SriLankaPlaceRecord): PlaceSummary {
    return {
        slug: p.slug,
        name: p.name,
        nameSi: p.nameSi ?? null,
        nameTa: p.nameTa ?? null,
        placeType: p.placeType,
        gnCode: p.gnCode ?? null,
        dsDivision: p.dsDivision,
        district: p.district,
        province: p.province,
        latitude: p.latitude,
        longitude: p.longitude,
        coordPrecision: p.coordPrecision,
        indexable: Boolean(p.indexable),
        nearestOffices: p.nearestOffices ?? [],
    };
}

export async function GET(request: NextRequest) {
    const sp = request.nextUrl.searchParams;
    const q = (sp.get("q") || "").trim().slice(0, 100);
    const district = (sp.get("district") || "").trim().slice(0, 60) || null;
    const limitParam = sp.get("limit");
    const rawLimit = limitParam ? Number(limitParam) : NaN;
    const limit = Number.isFinite(rawLimit) && rawLimit > 0 ? Math.min(Math.floor(rawLimit), 20) : 8;

    if (!q || q.length < 2) {
        return NextResponse.json(
            { query: q, places: [], matchedPlace: null, alternates: [] },
            { status: 200, headers: { "Cache-Control": CACHE_CONTROL } }
        );
    }

    try {
        const res = await searchPlaces(q, { district, limit });
        const places = res.places.map(toPlaceSummary);
        const matchedPlace = res.matchedPlace ? toPlaceSummary(res.matchedPlace) : null;
        const alternates: PlaceFallbackPayload["alternates"] = res.alternates.map((a) => {
            const top = a.nearestOffices?.[0];
            const eff = resolveEffectivePostalCode(a.nearestOffices ?? []);
            return {
                slug: a.slug,
                name: a.name,
                nameSi: a.nameSi ?? null,
                nameTa: a.nameTa ?? null,
                placeType: a.placeType,
                dsDivision: a.dsDivision,
                district: a.district,
                province: a.province,
                nearestPostalCode: eff?.postalCode || top?.postalCode || undefined,
                nearestOfficeName: top?.name || undefined,
                nearestDistanceKm: top?.distanceKm,
            };
        });

        return NextResponse.json(
            { query: q, places, matchedPlace, alternates },
            { status: 200, headers: { "Cache-Control": CACHE_CONTROL } }
        );
    } catch (err) {
        console.error("[api/places/search] Error:", err);
        return NextResponse.json(
            { query: q, places: [], matchedPlace: null, alternates: [] },
            { status: 200, headers: { "Cache-Control": "public, max-age=30" } }
        );
    }
}
