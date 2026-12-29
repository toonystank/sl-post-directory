/**
 * Phase 3 Spatial Precomputation:
 * Computes the Top-5 nearest Sri Lanka Post offices for every one of the 66,533 Sri Lanka places
 * using a fast spatial grid over the 4,036 geocoded Post Offices, guaranteeing:
 *  - #1 Nearest Post Office
 *  - Nearest Delivery Post Office with valid 5-digit postal code
 *  - Nearest Main Post Office
 *
 * Outputs:
 *  - scripts/cache/places/sri-lanka-places-enriched.json (full Postgres import source)
 *  - src/data/places-compact.json.gz (ultra-compact dictionary-compressed fallback bundle)
 *  - scripts/places-nearest-report.json (spot-check & distance distribution QA report)
 *
 * Run with: npx tsx scripts/precompute-nearest-offices.ts
 */
import * as fs from "fs";
import * as path from "path";
import * as zlib from "zlib";
import {
    isValidSriLankaCoord,
    selectNearestOffices,
    type GeoOfficeCandidate,
    type NearestOfficeResult,
} from "../src/lib/geo-nearest";
import { normalizePostalCode } from "../src/lib/site";
import type { PlaceCoordPrecision, PlaceType } from "../src/lib/place-search";
import type { BuiltPlaceRecord } from "./build-sri-lanka-places";

const CACHE_DIR = path.join(process.cwd(), "scripts", "cache", "places");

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

interface EnrichedOfficeInput {
    id: string;
    slug: string;
    name: string;
    postalCode: string;
    operatingHours?: string | null;
    rmsc?: string | null;
    latitude?: number | null;
    longitude?: number | null;
    coordPrecision?: string | null;
    controllingOfficeId?: string | null;
    fields: { name: string; value: string }[];
}

function getField(o: EnrichedOfficeInput, name: string): string {
    return o.fields?.find((f) => f.name === name)?.value?.trim() || "";
}

function main() {
    const startMs = Date.now();
    console.log("=== Phase 3: Precomputing Nearest Post Offices for All Sri Lanka Places ===");

    const officesRaw = JSON.parse(
        fs.readFileSync(path.join(process.cwd(), "src", "data", "offices-enriched.json"), "utf8")
    ) as EnrichedOfficeInput[];
    const placesRaw = JSON.parse(
        fs.readFileSync(path.join(CACHE_DIR, "sri-lanka-places-raw.json"), "utf8")
    ) as BuiltPlaceRecord[];

    const byId = new Map(officesRaw.map((o) => [o.id, o]));

    const officeCandidates: GeoOfficeCandidate[] = [];
    for (const o of officesRaw) {
        if (!isValidSriLankaCoord(o.latitude, o.longitude)) continue;
        const ctrl = o.controllingOfficeId ? byId.get(o.controllingOfficeId) : undefined;
        const rawPhone = getField(o, "Phone") || getField(o, "Telephone");
        officeCandidates.push({
            id: o.id,
            slug: o.slug,
            name: o.name,
            postalCode: normalizePostalCode(o.postalCode),
            shortCode: getField(o, "Short Code") || undefined,
            type: getField(o, "Type") || "Post Office",
            grade: getField(o, "Grade") || undefined,
            division: getField(o, "Division") || undefined,
            delivery: getField(o, "Delivery") || undefined,
            phone: rawPhone ? rawPhone.split("/")[0].trim() : undefined,
            rmsc: o.rmsc ?? null,
            operatingHours: o.operatingHours ?? null,
            latitude: o.latitude,
            longitude: o.longitude,
            coordPrecision: o.coordPrecision ?? null,
            controllingOffice: ctrl
                ? {
                      id: ctrl.id,
                      slug: ctrl.slug,
                      name: ctrl.name,
                      postalCode: normalizePostalCode(ctrl.postalCode),
                      shortCode: getField(ctrl, "Short Code") || undefined,
                  }
                : null,
        });
    }

    // Spatial hash grid: 0.25 deg cells (~27 km) -> querying 3x3 neighborhood covers ~40+ km radius!
    const CELL_SIZE = 0.25;
    const grid = new Map<string, GeoOfficeCandidate[]>();
    const cellKey = (lat: number, lon: number) => `${Math.floor(lat / CELL_SIZE)}:${Math.floor(lon / CELL_SIZE)}`;

    for (const cand of officeCandidates) {
        const k = cellKey(cand.latitude!, cand.longitude!);
        const list = grid.get(k) || [];
        list.push(cand);
        grid.set(k, list);
    }

    const gatherNearbyPool = (lat: number, lon: number): GeoOfficeCandidate[] => {
        const r0 = Math.floor(lat / CELL_SIZE);
        const c0 = Math.floor(lon / CELL_SIZE);
        // Expand 3x3 cell window (~55km), widen to 5x5 if sparse
        for (const radius of [1, 2]) {
            const pool: GeoOfficeCandidate[] = [];
            for (let dr = -radius; dr <= radius; dr++) {
                for (let dc = -radius; dc <= radius; dc++) {
                    const bucket = grid.get(`${r0 + dr}:${c0 + dc}`);
                    if (bucket) pool.push(...bucket);
                }
            }
            if (pool.length >= 25) return pool;
        }
        return officeCandidates;
    };

    // Dictionary tables for ultra-compact fallback bundle
    const distDict: string[] = [];
    const distMap = new Map<string, number>();
    const dsDict: string[] = [];
    const dsMap = new Map<string, number>();
    const provDict: string[] = [];
    const provMap = new Map<string, number>();
    const officeSlugDict: string[] = [];
    const officeSlugMap = new Map<string, number>();

    const intern = (map: Map<string, number>, arr: string[], val: string): number => {
        const existing = map.get(val);
        if (existing !== undefined) return existing;
        const idx = arr.length;
        arr.push(val);
        map.set(val, idx);
        return idx;
    };

    const enrichedPlaces: Array<BuiltPlaceRecord & { nearestOffices: NearestOfficeResult[] }> = [];
    const compactRows: unknown[] = [];
    const nearestDistances: number[] = [];

    for (const p of placesRaw) {
        const pool = gatherNearbyPool(p.latitude, p.longitude);
        const nearest = selectNearestOffices(p.latitude, p.longitude, pool, { limit: 5 });
        if (nearest.length === 0) continue;

        nearestDistances.push(nearest[0].distanceKm);
        enrichedPlaces.push({
            ...p,
            nearestOffices: nearest,
        });

        const typeCode = Math.max(0, PLACE_TYPE_CODES.indexOf(p.placeType));
        const precCode = Math.max(0, PRECISION_CODES.indexOf(p.coordPrecision));
        const flags = (p.indexable ? 1 : 0) | (precCode << 1);
        const dsIdx = intern(dsMap, dsDict, p.dsDivision);
        const distIdx = intern(distMap, distDict, p.district);
        const provIdx = intern(provMap, provDict, p.province);
        const nearCompact: number[] = [];
        for (const n of nearest) {
            const oIdx = intern(officeSlugMap, officeSlugDict, n.slug);
            const dist10 = Math.round(n.distanceKm * 10);
            let roleMask = 0;
            if (n.roles.includes("nearest")) roleMask |= 1;
            if (n.roles.includes("nearest_delivery")) roleMask |= 2;
            if (n.roles.includes("nearest_main")) roleMask |= 4;
            nearCompact.push(oIdx, dist10, roleMask);
        }

        compactRows.push([
            p.slug,
            p.name,
            p.nameSi || "",
            p.nameTa || "",
            typeCode,
            dsIdx,
            distIdx,
            provIdx,
            Math.round(p.latitude * 1e5),
            Math.round(p.longitude * 1e5),
            flags,
            p.population || 0,
            p.gnCode || "",
            p.altNames.slice(0, 4).join("|"),
            nearCompact,
        ]);
    }

    // Write full enriched JSON (git-ignored cache for Postgres importer)
    const enrichedOutPath = path.join(CACHE_DIR, "sri-lanka-places-enriched.json");
    fs.writeFileSync(enrichedOutPath, JSON.stringify(enrichedPlaces), "utf8");

    // Write compact gzipped fallback bundle to src/data/places-compact.json.gz
    const compactPayload = {
        v: `p1-${compactRows.length}`,
        count: compactRows.length,
        d: distDict,
        ds: dsDict,
        pr: provDict,
        o: officeSlugDict,
        r: compactRows,
    };
    const compactJson = JSON.stringify(compactPayload);
    const gzipped = zlib.gzipSync(Buffer.from(compactJson, "utf8"), { level: 9 });
    const compactOutPath = path.join(process.cwd(), "src", "data", "places-compact.json.gz");
    fs.writeFileSync(compactOutPath, gzipped);

    // Distance percentiles & spot-checks
    nearestDistances.sort((a, b) => a - b);
    const pct = (q: number) => nearestDistances[Math.min(nearestDistances.length - 1, Math.floor(nearestDistances.length * q))];

    const spotSlugs = [
        "karachchi-kilinochchi",
        "thunukkai-mullaitivu",
        "bambarakanda-badulla",
        "pahala-bomiriya-a-colombo",
        "medagama-monaragala",
        "udugampola-gampaha",
    ];
    const spotChecks: Record<string, unknown> = {};
    for (const s of spotSlugs) {
        const hit = enrichedPlaces.find((p) => p.slug === s);
        if (hit) {
            spotChecks[s] = {
                name: hit.name,
                nameSi: hit.nameSi,
                nameTa: hit.nameTa,
                type: hit.placeType,
                dsDivision: hit.dsDivision,
                district: hit.district,
                nearestOffices: hit.nearestOffices.map((n) => ({
                    name: n.name,
                    postalCode: n.postalCode,
                    type: n.type,
                    delivery: n.delivery,
                    distanceKm: n.distanceKm,
                    roles: n.roles,
                })),
            };
        }
    }

    const report = {
        generatedAt: new Date().toISOString(),
        elapsedMs: Date.now() - startMs,
        totalPlacesEnriched: enrichedPlaces.length,
        officePoolCount: officeCandidates.length,
        compactJsonRawMB: Number((compactJson.length / 1024 / 1024).toFixed(2)),
        compactGzipMB: Number((gzipped.length / 1024 / 1024).toFixed(2)),
        distanceKmStats: {
            medianP50: pct(0.5),
            p90: pct(0.9),
            p99: pct(0.99),
            max: nearestDistances[nearestDistances.length - 1],
        },
        spotChecks,
    };

    fs.writeFileSync(
        path.join(process.cwd(), "scripts", "places-nearest-report.json"),
        JSON.stringify(report, null, 2),
        "utf8"
    );

    console.log("\n=== Phase 3 Precomputation Summary ===");
    console.log(JSON.stringify(report, null, 2));
}

main();
