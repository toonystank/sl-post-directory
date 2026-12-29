/**
 * Lazy in-memory loader & search index for `src/data/places-compact.json.gz` (all 66,500+
 * Sri Lanka villages, GN divisions, DS divisions, towns, suburbs, hamlets & estates).
 *
 * Used automatically whenever:
 *  - `DATABASE_URL` is not configured (local dev / static fallback), OR
 *  - PostgreSQL `Place` table has not been seeded yet, OR
 *  - PostgreSQL is temporarily unreachable.
 *
 * On a persistent Node.js server, decompression happens once (~200ms) and every subsequent
 * search resolves in < 5ms from phonetic hash buckets + prefix indexes.
 */
import fs from "fs";
import path from "path";
import zlib from "zlib";
import { getLocalOfficeBySlug, loadLocalOffices } from "./local-sqlite";
import { formatSriLankaPhone, normalizePostalCode } from "./site";
import type { NearestOfficeResult, NearestOfficeRole } from "./geo-nearest";
import {
    buildSearchablePlaceMeta,
    compareRankedPlaces,
    preparePlaceQuery,
    scorePlaceMatch,
    type PlaceCoordPrecision,
    type PlaceType,
    type RankedPlaceResult,
    type SearchablePlaceMeta,
    type SriLankaPlaceRecord,
} from "./place-search";

const PLACE_TYPE_CODES: PlaceType[] = [
    "DS_DIVISION",
    "TOWN",
    "SUBURB",
    "GN_DIVISION",
    "VILLAGE",
    "HAMLET",
    "ESTATE",
];

const PRECISION_CODES: PlaceCoordPrecision[] = ["EXACT_POINT", "GN_CENTROID", "DS_CENTROID"];

type CompactPlaceRow = [
    string, // 0: slug
    string, // 1: name
    string, // 2: nameSi
    string, // 3: nameTa
    number, // 4: typeCode
    number, // 5: dsIdx
    number, // 6: distIdx
    number, // 7: provIdx
    number, // 8: latE5
    number, // 9: lonE5
    number, // 10: flags (bit0 = indexable, bits1..2 = coordPrecision)
    number, // 11: population
    string, // 12: gnCode
    string, // 13: altNames joined by "|"
    number[], // 14: [officeIdx, dist10, roleMask, ...]
];

interface CompactPlaceBundle {
    v: string;
    count: number;
    d: string[];
    ds: string[];
    pr: string[];
    o: string[];
    r: CompactPlaceRow[];
}

interface IndexedLocalPlace {
    row: CompactPlaceRow;
    meta: SearchablePlaceMeta;
    district: string;
    dsDivision: string;
    province: string;
    latitude: number;
    longitude: number;
    coordPrecision: PlaceCoordPrecision;
    indexable: boolean;
    gnCode: string | null;
    altNames: string[];
}

interface LoadedPlacesIndex {
    bundle: CompactPlaceBundle;
    all: IndexedLocalPlace[];
    bySlug: Map<string, IndexedLocalPlace>;
    byStrict: Map<string, IndexedLocalPlace[]>;
    byLoose: Map<string, IndexedLocalPlace[]>;
    byFirstChar: Map<string, IndexedLocalPlace[]>;
    indicEntries: IndexedLocalPlace[];
    indexableEntries: IndexedLocalPlace[];
    nearbyByOfficeSlug: Map<string, Array<{ entry: IndexedLocalPlace; distanceKm: number }>>;
}

let cachedIndex: LoadedPlacesIndex | null = null;
let loadAttempted = false;

function loadCompactPlacesIndex(): LoadedPlacesIndex | null {
    if (cachedIndex) return cachedIndex;
    if (loadAttempted) return null;
    loadAttempted = true;

    const gzPath = path.join(process.cwd(), "src", "data", "places-compact.json.gz");
    if (!fs.existsSync(gzPath)) {
        return null;
    }

    try {
        const compressed = fs.readFileSync(gzPath);
        const json = zlib.gunzipSync(compressed).toString("utf8");
        const bundle = JSON.parse(json) as CompactPlaceBundle;
        if (!bundle || !Array.isArray(bundle.r) || bundle.r.length === 0) {
            return null;
        }

        const all: IndexedLocalPlace[] = new Array(bundle.r.length);
        const bySlug = new Map<string, IndexedLocalPlace>();
        const byStrict = new Map<string, IndexedLocalPlace[]>();
        const byLoose = new Map<string, IndexedLocalPlace[]>();
        const byFirstChar = new Map<string, IndexedLocalPlace[]>();
        const indicEntries: IndexedLocalPlace[] = [];
        const indexableEntries: IndexedLocalPlace[] = [];
        const nearbyByOfficeSlug = new Map<
            string,
            Array<{ entry: IndexedLocalPlace; distanceKm: number }>
        >();

        const pushMap = (map: Map<string, IndexedLocalPlace[]>, key: string, item: IndexedLocalPlace) => {
            if (!key) return;
            let list = map.get(key);
            if (!list) {
                list = [];
                map.set(key, list);
            }
            list.push(item);
        };

        for (let i = 0; i < bundle.r.length; i++) {
            const row = bundle.r[i];
            const slug = row[0];
            const name = row[1];
            const nameSi = row[2] || null;
            const nameTa = row[3] || null;
            const placeType = PLACE_TYPE_CODES[row[4]] ?? "VILLAGE";
            const dsDivision = bundle.ds[row[5]] ?? "";
            const district = bundle.d[row[6]] ?? "";
            const province = bundle.pr[row[7]] ?? "";
            const latitude = row[8] / 1e5;
            const longitude = row[9] / 1e5;
            const flags = row[10] ?? 0;
            const indexable = (flags & 1) !== 0;
            const coordPrecision = PRECISION_CODES[(flags >> 1) & 3] ?? "GN_CENTROID";
            const population = row[11] ?? 0;
            const gnCode = row[12] || null;
            const altNames = row[13] ? row[13].split("|").filter(Boolean) : [];

            const meta = buildSearchablePlaceMeta({
                slug,
                name,
                nameSi,
                nameTa,
                altNames,
                placeType,
                gnCode,
                dsDivision,
                district,
                coordPrecision,
                population,
            });

            const entry: IndexedLocalPlace = {
                row,
                meta,
                district,
                dsDivision,
                province,
                latitude,
                longitude,
                coordPrecision,
                indexable,
                gnCode,
                altNames,
            };

            all[i] = entry;
            bySlug.set(slug, entry);
            pushMap(byStrict, meta.phoneticStrict, entry);
            pushMap(byLoose, meta.phoneticLoose, entry);
            if (meta.phoneticStrict.length > 0) {
                pushMap(byFirstChar, meta.phoneticStrict[0], entry);
            }
            for (const altStrict of meta.altStrict) {
                pushMap(byStrict, altStrict, entry);
                if (altStrict.length > 0 && altStrict[0] !== meta.phoneticStrict[0]) {
                    pushMap(byFirstChar, altStrict[0], entry);
                }
            }
            if (meta.nameSiNorm || meta.nameTaNorm) {
                indicEntries.push(entry);
            }
            if (indexable) {
                indexableEntries.push(entry);
            }

            // Build reverse index: officeSlug -> nearby places (only for primary nearest office slot to keep compact)
            const nearArr = row[14];
            if (Array.isArray(nearArr) && nearArr.length >= 3) {
                const primarySlug = bundle.o[nearArr[0]];
                const distKm = nearArr[1] / 10;
                if (primarySlug && distKm <= 12) {
                    let list = nearbyByOfficeSlug.get(primarySlug);
                    if (!list) {
                        list = [];
                        nearbyByOfficeSlug.set(primarySlug, list);
                    }
                    list.push({ entry, distanceKm: distKm });
                }
            }
        }

        // Keep each office's nearby places sorted by prominence & proximity
        for (const list of nearbyByOfficeSlug.values()) {
            list.sort((a, b) => {
                if (a.entry.meta.typeRank !== b.entry.meta.typeRank) {
                    return a.entry.meta.typeRank - b.entry.meta.typeRank;
                }
                return a.distanceKm - b.distanceKm;
            });
        }

        cachedIndex = {
            bundle,
            all,
            bySlug,
            byStrict,
            byLoose,
            byFirstChar,
            indicEntries,
            indexableEntries,
            nearbyByOfficeSlug,
        };
        return cachedIndex;
    } catch (err) {
        console.error("[local-places] Failed to load places-compact.json.gz:", err);
        return null;
    }
}

function hydrateNearestOffices(bundle: CompactPlaceBundle, nearArr: number[]): NearestOfficeResult[] {
    if (!Array.isArray(nearArr) || nearArr.length < 3) return [];
    loadLocalOffices();
    const out: NearestOfficeResult[] = [];
    for (let i = 0; i + 2 < nearArr.length; i += 3) {
        const slug = bundle.o[nearArr[i]];
        const distanceKm = Number((nearArr[i + 1] / 10).toFixed(1));
        const roleMask = nearArr[i + 2];
        if (!slug) continue;
        const office = getLocalOfficeBySlug(slug);
        if (!office) continue;

        const getField = (name: string) =>
            office.fields.find((f) => f.name === name)?.value?.trim() || "";
        const roles: NearestOfficeRole[] = [];
        if ((roleMask & 1) !== 0) roles.push("nearest");
        if ((roleMask & 2) !== 0) roles.push("nearest_delivery");
        if ((roleMask & 4) !== 0) roles.push("nearest_main");

        const rawPhone = getField("Phone") || getField("Telephone");
        const phone = rawPhone ? formatSriLankaPhone(rawPhone.split("/")[0].trim()) : undefined;

        out.push({
            officeId: office.id,
            slug: office.slug,
            name: office.name,
            postalCode: normalizePostalCode(office.postalCode),
            shortCode: getField("Short Code") || undefined,
            type: getField("Type") || "Post Office",
            division: getField("Division") || "",
            delivery: getField("Delivery") || "",
            phone,
            rmsc: office.rmsc,
            operatingHours: office.operatingHours,
            latitude: office.latitude ?? 0,
            longitude: office.longitude ?? 0,
            coordPrecision: office.coordPrecision ?? undefined,
            distanceKm,
            roles,
            controllingOffice: office.controllingOffice
                ? {
                      slug: office.controllingOffice.slug,
                      name: office.controllingOffice.name,
                      postalCode: normalizePostalCode(office.controllingOffice.postalCode),
                      shortCode: office.controllingOffice.shortCode,
                  }
                : null,
        });
    }
    return out;
}

function hydratePlace(bundle: CompactPlaceBundle, entry: IndexedLocalPlace): SriLankaPlaceRecord {
    const row = entry.row;
    return {
        slug: row[0],
        name: row[1],
        nameSi: row[2] || null,
        nameTa: row[3] || null,
        altNames: entry.altNames,
        placeType: entry.meta.placeType,
        gnCode: entry.gnCode,
        dsDivision: entry.dsDivision,
        district: entry.district,
        province: entry.province,
        latitude: entry.latitude,
        longitude: entry.longitude,
        coordPrecision: entry.coordPrecision,
        population: entry.meta.population,
        indexable: entry.indexable,
        phoneticStrict: entry.meta.phoneticStrict,
        phoneticLoose: entry.meta.phoneticLoose,
        nearestOffices: hydrateNearestOffices(bundle, row[14]),
    };
}

export function getLocalPlaceBySlug(slug: string): SriLankaPlaceRecord | null {
    const idx = loadCompactPlacesIndex();
    if (!idx) return null;
    const hit = idx.bySlug.get(slug.trim().toLowerCase());
    return hit ? hydratePlace(idx.bundle, hit) : null;
}

export function getLocalIndexablePlaces(): Array<{
    slug: string;
    name: string;
    district: string;
    placeType: PlaceType;
}> {
    const idx = loadCompactPlacesIndex();
    if (!idx) return [];
    return idx.indexableEntries.map((e) => ({
        slug: e.row[0],
        name: e.row[1],
        district: e.district,
        placeType: e.meta.placeType,
    }));
}

export function getLocalNearbyPlacesForOffice(
    officeSlug: string,
    limit = 12
): Array<{
    slug: string;
    name: string;
    nameSi: string | null;
    nameTa: string | null;
    placeType: PlaceType;
    district: string;
    dsDivision: string;
    distanceKm: number;
}> {
    const idx = loadCompactPlacesIndex();
    if (!idx) return [];
    const list = idx.nearbyByOfficeSlug.get(officeSlug) || [];
    const out: Array<{
        slug: string;
        name: string;
        nameSi: string | null;
        nameTa: string | null;
        placeType: PlaceType;
        district: string;
        dsDivision: string;
        distanceKm: number;
    }> = [];
    const seenNames = new Set<string>();
    for (const item of list) {
        const key = item.entry.meta.phoneticStrict;
        if (seenNames.has(key)) continue;
        seenNames.add(key);
        out.push({
            slug: item.entry.row[0],
            name: item.entry.row[1],
            nameSi: item.entry.row[2] || null,
            nameTa: item.entry.row[3] || null,
            placeType: item.entry.meta.placeType,
            district: item.entry.district,
            dsDivision: item.entry.dsDivision,
            distanceKm: item.distanceKm,
        });
        if (out.length >= limit) break;
    }
    return out;
}

export function searchLocalPlaces(
    rawQuery: string,
    options: { district?: string | null; limit?: number } = {}
): SriLankaPlaceRecord[] {
    const trimmed = rawQuery.trim();
    if (!trimmed || trimmed.length < 2) return [];
    const idx = loadCompactPlacesIndex();
    if (!idx) return [];

    const pq = preparePlaceQuery(trimmed);
    const limit = Math.min(Math.max(options.limit ?? 12, 1), 30);
    const districtFilterLower = (options.district || "").trim().toLowerCase();

    // Candidate narrowing for < 5ms latency over 66,533 rows
    let candidatePool: IndexedLocalPlace[];

    if (pq.isIndic) {
        candidatePool = idx.indicEntries;
    } else if (pq.qTokens.length >= 2) {
        // Multi-token query ("Medagama Kandy", "Pahala Bomiriya"): narrow by first token's phonetic bucket
        const firstStrict = pq.qTokensStrict[0] || "";
        const bucketSet = new Set<IndexedLocalPlace>();
        if (firstStrict) {
            for (const e of idx.byFirstChar.get(firstStrict[0]) || []) bucketSet.add(e);
            // Also check v/w twin bucket
            if (firstStrict[0] === "w") {
                for (const e of idx.byFirstChar.get("v") || []) bucketSet.add(e);
            }
        }
        candidatePool = bucketSet.size > 0 ? Array.from(bucketSet) : idx.all;
    } else {
        // Single-token query: check exact phonetic buckets first, then first-letter bucket (+ substring fallback if sparse)
        const exactStrict = idx.byStrict.get(pq.qStrict) || [];
        const exactLoose = pq.qLoose.length >= 4 ? idx.byLoose.get(pq.qLoose) || [] : [];
        if (exactStrict.length >= 8) {
            // Fast path when exact phonetic matches already exist (e.g. "Karachchi", "Medagama")
            candidatePool = Array.from(new Set([...exactStrict, ...exactLoose]));
        } else {
            const firstChar = pq.qStrict[0];
            const bucket = firstChar ? idx.byFirstChar.get(firstChar) || [] : [];
            if (exactStrict.length > 0 || bucket.length > 0) {
                candidatePool = Array.from(new Set([...exactStrict, ...exactLoose, ...bucket]));
            } else {
                candidatePool = idx.all;
            }
        }
    }

    const scored: RankedPlaceResult<IndexedLocalPlace>[] = [];
    const seenSlugs = new Set<string>();

    const scanPool = (pool: IndexedLocalPlace[]) => {
        for (const entry of pool) {
            if (seenSlugs.has(entry.meta.slug)) continue;
            if (districtFilterLower && entry.meta.districtLower !== districtFilterLower) continue;
            const m = scorePlaceMatch(entry.meta, pq);
            if (m) {
                seenSlugs.add(entry.meta.slug);
                scored.push({
                    item: entry,
                    meta: entry.meta,
                    score: m.score,
                    matchKind: m.matchKind,
                    isCorrection: m.isCorrection,
                });
            }
        }
    };

    scanPool(candidatePool);

    // If first-char bucket yielded nothing (e.g. typo on first letter or substring query), fall back to full scan
    if (scored.length === 0 && candidatePool !== idx.all && !pq.isIndic && pq.qStrict.length >= 4) {
        scanPool(idx.all);
    }

    scored.sort((a, b) => compareRankedPlaces(a, b, districtFilterLower || undefined));

    return scored.slice(0, limit).map((r) => hydratePlace(idx.bundle, r.item));
}

export function getLocalPlacesTotalCount(): number {
    return loadCompactPlacesIndex()?.all.length ?? 0;
}

/**
 * Hydrates every place from the git-tracked `src/data/places-compact.json.gz` bundle
 * so production PostgreSQL seeding (`scripts/apply-places-data.ts --apply`) works
 * directly on a fresh server clone without needing the gitignored `scripts/cache/` directory.
 */
export function getAllLocalPlacesForImport(): SriLankaPlaceRecord[] {
    const idx = loadCompactPlacesIndex();
    if (!idx) return [];
    return idx.all.map((entry) => hydratePlace(idx.bundle, entry));
}
