/**
 * Unified Place data access layer:
 * Uses PostgreSQL (`Place` table with `pg_trgm` + phonetic indexes) when `DATABASE_URL` is set
 * and seeded, and falls back transparently to `src/data/places-compact.json.gz` (`local-places.ts`)
 * so the feature works identically in local dev, preview builds, and self-hosted deployments.
 */
import { Prisma } from "@prisma/client";
import { hasDatabaseUrl, prisma } from "./prisma";
import { escapeSqlLike } from "./security";
import {
    isValidSriLankaCoord,
    selectNearestOffices,
    type GeoOfficeCandidate,
    type NearestOfficeResult,
} from "./geo-nearest";
import {
    buildSearchablePlaceMeta,
    compareRankedPlaces,
    generatePlaceSqlVariants,
    preparePlaceQuery,
    scorePlaceMatch,
    type PlaceCoordPrecision,
    type PlaceType,
    type RankedPlaceResult,
    type SriLankaPlaceRecord,
} from "./place-search";
import {
    getLocalIndexablePlaces,
    getLocalNearbyPlacesForOffice,
    getLocalPlaceBySlug,
    searchLocalPlaces,
} from "./local-places";
import { formatSriLankaPhone, normalizePostalCode } from "./site";

const DB_PLACE_CHECK_TTL_MS = 5 * 60 * 1000;
let dbHasPlacesCache: { hasRows: boolean; checkedAt: number } | null = null;

async function isDbPlaceTablePopulated(): Promise<boolean> {
    if (!hasDatabaseUrl) return false;
    if (dbHasPlacesCache && Date.now() - dbHasPlacesCache.checkedAt < DB_PLACE_CHECK_TTL_MS) {
        return dbHasPlacesCache.hasRows;
    }
    try {
        const one = await prisma.place.findFirst({ select: { id: true } });
        const hasRows = Boolean(one);
        dbHasPlacesCache = { hasRows, checkedAt: Date.now() };
        return hasRows;
    } catch {
        dbHasPlacesCache = { hasRows: false, checkedAt: Date.now() };
        return false;
    }
}

function mapDbPlace(row: {
    id: string;
    slug: string;
    name: string;
    nameSi: string | null;
    nameTa: string | null;
    altNames: string[];
    placeType: string;
    gnCode: string | null;
    dsDivision: string;
    district: string;
    province: string;
    latitude: number;
    longitude: number;
    coordPrecision: string;
    population: number;
    indexable: boolean;
    phoneticStrict: string;
    phoneticLoose: string;
    nearestOffices: Prisma.JsonValue;
}): SriLankaPlaceRecord {
    const nearest = Array.isArray(row.nearestOffices)
        ? (row.nearestOffices as unknown as NearestOfficeResult[])
        : [];
    return {
        id: row.id,
        slug: row.slug,
        name: row.name,
        nameSi: row.nameSi,
        nameTa: row.nameTa,
        altNames: row.altNames || [],
        placeType: row.placeType as PlaceType,
        gnCode: row.gnCode,
        dsDivision: row.dsDivision,
        district: row.district,
        province: row.province,
        latitude: row.latitude,
        longitude: row.longitude,
        coordPrecision: row.coordPrecision as PlaceCoordPrecision,
        population: row.population,
        indexable: row.indexable,
        phoneticStrict: row.phoneticStrict,
        phoneticLoose: row.phoneticLoose,
        nearestOffices: nearest,
    };
}

export interface PlaceSearchResultSet {
    places: SriLankaPlaceRecord[];
    matchedPlace: SriLankaPlaceRecord | null;
    alternates: SriLankaPlaceRecord[];
}

function buildPlaceResultSet(places: SriLankaPlaceRecord[]): PlaceSearchResultSet {
    if (places.length === 0) {
        return { places: [], matchedPlace: null, alternates: [] };
    }
    const matchedPlace = places[0];
    // Prioritize true homonyms (same phonetic name in another DS Division or District)
    // so users searching "Uda Bowala" or "Elagolla" immediately see all matching villages.
    const sameName: SriLankaPlaceRecord[] = [];
    const others: SriLankaPlaceRecord[] = [];
    for (let i = 1; i < places.length; i++) {
        const p = places[i];
        if (
            p.phoneticStrict === matchedPlace.phoneticStrict ||
            p.phoneticLoose === matchedPlace.phoneticLoose
        ) {
            sameName.push(p);
        } else {
            others.push(p);
        }
    }

    const candidates = sameName.length > 0 ? sameName : others;
    const alternates: SriLankaPlaceRecord[] = [];
    const seenDistrictDs = new Set<string>([
        `${matchedPlace.district.toLowerCase()}|${matchedPlace.dsDivision.toLowerCase()}`,
    ]);
    for (const p of candidates) {
        if (alternates.length >= 6) break;
        const key = `${p.district.toLowerCase()}|${p.dsDivision.toLowerCase()}`;
        if (seenDistrictDs.has(key) && candidates.length > 6) continue;
        seenDistrictDs.add(key);
        alternates.push(p);
    }
    return { places, matchedPlace, alternates };
}

export async function searchPlaces(
    rawQuery: string,
    options: { district?: string | null; limit?: number } = {}
): Promise<PlaceSearchResultSet> {
    const trimmed = rawQuery.trim();
    if (!trimmed || trimmed.length < 2) {
        return { places: [], matchedPlace: null, alternates: [] };
    }
    const limit = Math.min(Math.max(options.limit ?? 12, 1), 30);
    const districtFilter = (options.district || "").trim();

    if (await isDbPlaceTablePopulated()) {
        try {
            const pq = preparePlaceQuery(trimmed);
            const sqlVariants = generatePlaceSqlVariants(trimmed);
            const activeVariants = sqlVariants.length > 0 ? sqlVariants : [pq.cleaned || trimmed];

            const matchConditions: Prisma.Sql[] = [];
            if (pq.isIndic && pq.indicNorm) {
                const esc = escapeSqlLike(pq.indicNorm);
                matchConditions.push(
                    Prisma.sql`"nameSi" ILIKE ${esc + "%"} ESCAPE '\\'`,
                    Prisma.sql`"nameTa" ILIKE ${esc + "%"} ESCAPE '\\'`,
                    Prisma.sql`"nameSi" ILIKE ${"%" + esc + "%"} ESCAPE '\\'`,
                    Prisma.sql`"nameTa" ILIKE ${"%" + esc + "%"} ESCAPE '\\'`
                );
            } else {
                if (pq.qStrict.length >= 3) {
                    const escStrict = escapeSqlLike(pq.qStrict);
                    matchConditions.push(
                        Prisma.sql`"phoneticStrict" = ${pq.qStrict}`,
                        Prisma.sql`"phoneticStrict" LIKE ${escStrict + "%"} ESCAPE '\\'`,
                        Prisma.sql`similarity("phoneticStrict", ${pq.qStrict}) > 0.35`
                    );
                }
                if (pq.qLoose.length >= 4) {
                    matchConditions.push(Prisma.sql`"phoneticLoose" = ${pq.qLoose}`);
                }
                for (const v of activeVariants) {
                    const esc = escapeSqlLike(v);
                    matchConditions.push(
                        Prisma.sql`name ILIKE ${esc + "%"} ESCAPE '\\'`,
                        Prisma.sql`similarity(name, ${v}) > 0.3`
                    );
                }
                // Multi-token: allow first word phonetic prefix so "Medagama Kandy" pulls Medagama rows cleanly
                if (pq.qTokensStrict.length >= 2 && pq.qTokensStrict[0].length >= 3) {
                    const escTok0 = escapeSqlLike(pq.qTokensStrict[0]);
                    matchConditions.push(Prisma.sql`"phoneticStrict" LIKE ${escTok0 + "%"} ESCAPE '\\'`);
                }
            }

            if (matchConditions.length > 0) {
                const whereParts: Prisma.Sql[] = [
                    Prisma.sql`(${Prisma.join(matchConditions, " OR ")})`,
                ];
                if (districtFilter) {
                    whereParts.push(Prisma.sql`LOWER(district) = LOWER(${districtFilter})`);
                }
                const whereSql = Prisma.join(whereParts, " AND ");

                const rawIds = await prisma.$queryRaw<{ id: string }[]>`
                    SELECT id
                    FROM "Place"
                    WHERE ${whereSql}
                    ORDER BY
                        CASE WHEN "phoneticStrict" = ${pq.qStrict} THEN 0 ELSE 1 END ASC,
                        population DESC,
                        name ASC
                    LIMIT 80
                `;

                if (rawIds.length > 0) {
                    const rows = await prisma.place.findMany({
                        where: { id: { in: rawIds.map((r) => r.id) } },
                    });
                    const mapped = rows.map(mapDbPlace);
                    const scored: RankedPlaceResult<SriLankaPlaceRecord>[] = [];
                    for (const p of mapped) {
                        const meta = buildSearchablePlaceMeta(p);
                        const m = scorePlaceMatch(meta, pq);
                        if (m) {
                            scored.push({
                                item: p,
                                meta,
                                score: m.score,
                                matchKind: m.matchKind,
                                isCorrection: m.isCorrection,
                            });
                        }
                    }
                    scored.sort((a, b) =>
                        compareRankedPlaces(a, b, districtFilter ? districtFilter.toLowerCase() : undefined)
                    );
                    return buildPlaceResultSet(scored.slice(0, limit).map((s) => s.item));
                }
                return { places: [], matchedPlace: null, alternates: [] };
            }
        } catch (err) {
            console.error("[places-db] DB search failed, falling back to local places:", err);
        }
    }

    const local = searchLocalPlaces(trimmed, { district: districtFilter || null, limit });
    return buildPlaceResultSet(local);
}

export async function getPlaceBySlug(slug: string): Promise<SriLankaPlaceRecord | null> {
    const clean = decodeURIComponent(slug).trim().toLowerCase();
    if (!clean) return null;

    if (await isDbPlaceTablePopulated()) {
        try {
            const row = await prisma.place.findUnique({ where: { slug: clean } });
            if (row) return mapDbPlace(row);
        } catch {
            // fall through to local
        }
    }
    return getLocalPlaceBySlug(clean);
}

export async function getIndexablePlacesForSitemap(): Promise<
    Array<{ slug: string; name: string; district: string; placeType: PlaceType }>
> {
    if (await isDbPlaceTablePopulated()) {
        try {
            const rows = await prisma.place.findMany({
                where: { indexable: true },
                select: { slug: true, name: true, district: true, placeType: true },
                orderBy: [{ district: "asc" }, { name: "asc" }],
            });
            if (rows.length > 0) {
                return rows.map((r) => ({
                    slug: r.slug,
                    name: r.name,
                    district: r.district,
                    placeType: r.placeType as PlaceType,
                }));
            }
        } catch {
            // fall through to local
        }
    }
    return getLocalIndexablePlaces();
}

export async function getNearbyPlacesForOffice(
    officeSlug: string,
    limit = 12
): Promise<
    Array<{
        slug: string;
        name: string;
        nameSi: string | null;
        nameTa: string | null;
        placeType: PlaceType;
        district: string;
        dsDivision: string;
        distanceKm: number;
    }>
> {
    // Fast reverse-indexed lookup from local bundle (works identically with or without Postgres!)
    return getLocalNearbyPlacesForOffice(officeSlug, limit);
}

/**
 * Recomputes `Place.nearestOffices` in PostgreSQL for all places within a ~25 km bounding box
 * after an admin edits or adds a Post Office's coordinates. Safe no-op when Place table is empty.
 */
export async function recomputeNearbyPlacesInDb(lat: number, lon: number): Promise<number> {
    if (!isValidSriLankaCoord(lat, lon)) return 0;
    if (!(await isDbPlaceTablePopulated())) return 0;

    const placeRadiusDeg = 0.22; // ~24 km
    const officeRadiusDeg = 0.45; // ~50 km search window for nearest offices

    try {
        const [affectedPlaces, nearbyOffices] = await Promise.all([
            prisma.place.findMany({
                where: {
                    latitude: { gte: lat - placeRadiusDeg, lte: lat + placeRadiusDeg },
                    longitude: { gte: lon - placeRadiusDeg, lte: lon + placeRadiusDeg },
                },
                select: { id: true, latitude: true, longitude: true },
                take: 2000,
            }),
            prisma.postOffice.findMany({
                where: {
                    latitude: { gte: lat - officeRadiusDeg, lte: lat + officeRadiusDeg },
                    longitude: { gte: lon - officeRadiusDeg, lte: lon + officeRadiusDeg },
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
                    fields: {
                        where: {
                            name: { in: ["Type", "Grade", "Division", "Delivery", "Phone", "Telephone", "Short Code"] },
                        },
                        select: { name: true, value: true },
                    },
                },
            }),
        ]);

        if (affectedPlaces.length === 0 || nearbyOffices.length === 0) return 0;

        const candidates: GeoOfficeCandidate[] = nearbyOffices.map((o) => {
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

        const BATCH = 100;
        for (let i = 0; i < affectedPlaces.length; i += BATCH) {
            const chunk = affectedPlaces.slice(i, i + BATCH);
            await prisma.$transaction(
                chunk.map((p) => {
                    const nearest = selectNearestOffices(p.latitude, p.longitude, candidates, { limit: 5 });
                    return prisma.place.update({
                        where: { id: p.id },
                        data: { nearestOffices: JSON.parse(JSON.stringify(nearest)) },
                    });
                })
            );
        }
        return affectedPlaces.length;
    } catch (err) {
        console.error("[places-db] Failed to recompute nearby places:", err);
        return 0;
    }
}

/**
 * Recomputes Top-5 `nearestOffices` for a single Place in PostgreSQL (used by the Admin Places Manager).
 */
export async function recomputeSinglePlaceNearestOfficesInDb(
    placeId: string,
    lat: number,
    lon: number
): Promise<NearestOfficeResult[]> {
    if (!isValidSriLankaCoord(lat, lon) || !hasDatabaseUrl) return [];

    const officeRadiusDeg = 0.55; // ~60 km search window
    const nearbyOffices = await prisma.postOffice.findMany({
        where: {
            latitude: { gte: lat - officeRadiusDeg, lte: lat + officeRadiusDeg },
            longitude: { gte: lon - officeRadiusDeg, lte: lon + officeRadiusDeg },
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
            fields: {
                where: {
                    name: { in: ["Type", "Grade", "Division", "Delivery", "Phone", "Telephone", "Short Code"] },
                },
                select: { name: true, value: true },
            },
        },
    });

    const candidates: GeoOfficeCandidate[] = nearbyOffices.map((o) => {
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

    const nearest = selectNearestOffices(lat, lon, candidates, { limit: 5 });
    await prisma.place.update({
        where: { id: placeId },
        data: { nearestOffices: JSON.parse(JSON.stringify(nearest)) },
    });
    return nearest;
}
