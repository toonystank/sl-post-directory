import { NextRequest, NextResponse } from "next/server";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { loadLocalOffices } from "@/lib/local-sqlite";
import {
    isValidSriLankaCoord,
    selectNearestOffices,
    type GeoOfficeCandidate,
} from "@/lib/geo-nearest";
import { formatSriLankaPhone, normalizePostalCode } from "@/lib/site";

export async function GET(request: NextRequest) {
    const sp = request.nextUrl.searchParams;
    const lat = Number(sp.get("lat"));
    const lng = Number(sp.get("lng") ?? sp.get("lon"));
    const limitParam = sp.get("limit");
    const rawLimit = limitParam ? Number(limitParam) : NaN;
    const limit = Number.isFinite(rawLimit) && rawLimit > 0 ? Math.min(Math.floor(rawLimit), 20) : 10;
    const deliveryOnly = sp.get("delivery") === "yes";
    const mainOnly = sp.get("main") === "1" || sp.get("main") === "true";

    if (!Number.isFinite(lat) || !Number.isFinite(lng)) {
        return NextResponse.json({ error: "Valid lat and lng parameters are required" }, { status: 400 });
    }

    if (!isValidSriLankaCoord(lat, lng)) {
        return NextResponse.json(
            {
                error: "Coordinates are outside Sri Lanka",
                outsideSriLanka: true,
                offices: [],
                results: [],
            },
            { status: 200, headers: { "Cache-Control": "public, max-age=60" } }
        );
    }

    const fromLocal = () => {
        const local = loadLocalOffices();
        const candidates: GeoOfficeCandidate[] = [];
        for (const o of local) {
            if (!isValidSriLankaCoord(o.latitude, o.longitude)) continue;
            const gf = (n: string) => o.fields.find((f) => f.name === n)?.value?.trim() || "";
            const rawPhone = gf("Phone") || gf("Telephone");
            candidates.push({
                id: o.id,
                slug: o.slug,
                name: o.name,
                postalCode: normalizePostalCode(o.postalCode),
                shortCode: gf("Short Code") || undefined,
                type: gf("Type") || "Post Office",
                grade: gf("Grade") || undefined,
                division: gf("Division") || undefined,
                delivery: gf("Delivery") || undefined,
                phone: rawPhone ? formatSriLankaPhone(rawPhone.split("/")[0].trim()) : undefined,
                rmsc: o.rmsc,
                operatingHours: o.operatingHours,
                latitude: o.latitude,
                longitude: o.longitude,
                coordPrecision: o.coordPrecision,
                controllingOffice: o.controllingOffice
                    ? {
                          id: o.controllingOffice.id,
                          slug: o.controllingOffice.slug,
                          name: o.controllingOffice.name,
                          postalCode: normalizePostalCode(o.controllingOffice.postalCode),
                          shortCode: o.controllingOffice.shortCode,
                      }
                    : null,
            });
        }
        const results = selectNearestOffices(lat, lng, candidates, {
            limit,
            deliveryOnly,
            mainOnly,
        });
        const localBySlug = new Map(local.map((o) => [o.slug, o]));
        const offices = results
            .map((r) => {
                const o = localBySlug.get(r.slug);
                if (!o) return null;
                return {
                    id: o.id,
                    slug: o.slug,
                    name: o.name,
                    postalCode: normalizePostalCode(o.postalCode),
                    latitude: o.latitude,
                    longitude: o.longitude,
                    coordPrecision: o.coordPrecision,
                    operatingHours: o.operatingHours,
                    services: o.services,
                    rmsc: o.rmsc,
                    fields: o.fields.map((f) => ({ name: f.name, value: f.value })),
                    controllingOffice: o.controllingOffice,
                    controlledOffices: o.controlledOffices,
                    distanceKm: r.distanceKm,
                    nearestRoles: r.roles,
                };
            })
            .filter(Boolean);
        return { results, offices };
    };

    if (!hasDatabaseUrl) {
        const payload = fromLocal();
        return NextResponse.json(
            { lat, lng, ...payload },
            { status: 200, headers: { "Cache-Control": "public, max-age=60" } }
        );
    }

    try {
        // Fast bounding-box query (~45 km radius) in PostgreSQL
        const radiusDeg = 0.42;
        const rows = await prisma.postOffice.findMany({
            where: {
                latitude: { gte: lat - radiusDeg, lte: lat + radiusDeg },
                longitude: { gte: lng - radiusDeg, lte: lng + radiusDeg },
            },
            select: {
                id: true,
                slug: true,
                name: true,
                postalCode: true,
                latitude: true,
                longitude: true,
                coordPrecision: true,
                operatingHours: true,
                services: true,
                rmsc: true,
                controllingOffice: {
                    select: {
                        id: true,
                        slug: true,
                        name: true,
                        postalCode: true,
                        fields: { where: { name: "Short Code" }, select: { value: true } },
                    },
                },
                controlledOffices: {
                    select: { id: true, slug: true, name: true, postalCode: true },
                },
                fields: {
                    where: {
                        name: {
                            in: [
                                "Type",
                                "Phone",
                                "Telephone",
                                "Division",
                                "Delivery",
                                "Is24Hour",
                                "Working Hours",
                                "Short Code",
                                "Grade",
                            ],
                        },
                    },
                    select: { name: true, value: true },
                },
            },
        });

        // If Postgres offices haven't had coordinates synced yet (< 3 nearby), fall back seamlessly to enriched local JSON!
        if (rows.length < 3) {
            const payload = fromLocal();
            return NextResponse.json(
                { lat, lng, ...payload },
                { status: 200, headers: { "Cache-Control": "public, max-age=60" } }
            );
        }

        const candidates: GeoOfficeCandidate[] = rows.map((o) => {
            const gf = (n: string) => o.fields.find((f) => f.name === n)?.value?.trim() || "";
            const rawPhone = gf("Phone") || gf("Telephone");
            return {
                id: o.id,
                slug: o.slug,
                name: o.name,
                postalCode: normalizePostalCode(o.postalCode),
                shortCode: gf("Short Code") || undefined,
                type: gf("Type") || "Post Office",
                grade: gf("Grade") || undefined,
                division: gf("Division") || undefined,
                delivery: gf("Delivery") || undefined,
                phone: rawPhone ? formatSriLankaPhone(rawPhone.split("/")[0].trim()) : undefined,
                rmsc: o.rmsc,
                operatingHours: o.operatingHours,
                latitude: o.latitude,
                longitude: o.longitude,
                coordPrecision: o.coordPrecision,
                controllingOffice: o.controllingOffice
                    ? {
                          id: o.controllingOffice.id,
                          slug: o.controllingOffice.slug,
                          name: o.controllingOffice.name,
                          postalCode: normalizePostalCode(o.controllingOffice.postalCode),
                          shortCode: o.controllingOffice.fields[0]?.value,
                      }
                    : null,
            };
        });

        const results = selectNearestOffices(lat, lng, candidates, {
            limit,
            deliveryOnly,
            mainOnly,
        });
        const rowById = new Map(rows.map((r) => [r.id, r]));
        const offices = results
            .map((r) => {
                const o = rowById.get(r.officeId);
                if (!o) return null;
                return {
                    id: o.id,
                    slug: o.slug,
                    name: o.name,
                    postalCode: normalizePostalCode(o.postalCode),
                    latitude: o.latitude,
                    longitude: o.longitude,
                    coordPrecision: o.coordPrecision,
                    operatingHours: o.operatingHours,
                    services: o.services,
                    rmsc: o.rmsc,
                    fields: o.fields.map((f) =>
                        f.name === "Phone" || f.name === "Telephone"
                            ? { ...f, value: formatSriLankaPhone(f.value) }
                            : f
                    ),
                    controllingOffice: o.controllingOffice
                        ? {
                              id: o.controllingOffice.id,
                              slug: o.controllingOffice.slug,
                              name: o.controllingOffice.name,
                              postalCode: normalizePostalCode(o.controllingOffice.postalCode),
                              shortCode: o.controllingOffice.fields[0]?.value,
                          }
                        : null,
                    controlledOffices: o.controlledOffices.map((c) => ({
                        ...c,
                        postalCode: normalizePostalCode(c.postalCode),
                    })),
                    distanceKm: r.distanceKm,
                    nearestRoles: r.roles,
                };
            })
            .filter(Boolean);

        return NextResponse.json(
            { lat, lng, results, offices },
            { status: 200, headers: { "Cache-Control": "public, max-age=60" } }
        );
    } catch {
        const payload = fromLocal();
        return NextResponse.json(
            { lat, lng, ...payload },
            { status: 200, headers: { "Cache-Control": "public, max-age=60" } }
        );
    }
}
