/**
 * Phase 1 Builder: Merges HDX ADM3/ADM4 official centroids, MOHA trilingual GN & Village registries,
 * GeoNames LK.txt (populated places + localities + estates), OpenStreetMap Sri Lanka places, and
 * srilanka-cities.sql into a single clean, deduplicated, coordinate-complete Sri Lanka places dataset.
 *
 * Output:
 *  - scripts/cache/places/sri-lanka-places-raw.json
 *  - scripts/places-build-report.json
 *
 * Run with: npx tsx scripts/build-sri-lanka-places.ts
 */
import * as fs from "fs";
import * as path from "path";
import { toSriLankanPhonetic, toSriLankanPhoneticLoose } from "../src/lib/office-search";
import { haversineKm, isValidSriLankaCoord } from "../src/lib/geo-nearest";
import type { PlaceCoordPrecision, PlaceType } from "../src/lib/place-search";
import {
    DISTRICT_TO_PROVINCE,
    isCoordInDistrictBbox,
    normalizeDistrictName,
    normalizeProvinceName,
    type CanonicalDistrict,
} from "./lib/postal-division-map";
import type { HdxAdminCentroid } from "./harvest-sri-lanka-places";

const CACHE_DIR = path.join(process.cwd(), "scripts", "cache", "places");

export interface BuiltPlaceRecord {
    slug: string;
    name: string;
    nameSi: string | null;
    nameTa: string | null;
    altNames: string[];
    placeType: PlaceType;
    gnCode: string | null;
    dsDivision: string;
    district: CanonicalDistrict;
    province: string;
    latitude: number;
    longitude: number;
    coordPrecision: PlaceCoordPrecision;
    population: number;
    indexable: boolean;
    phoneticStrict: string;
    phoneticLoose: string;
    sources: string[];
}

const URBAN_STREET_RE =
    /(?:^|\s)(?:rd|road|street|st|lane|ln|mw|mawatha|avenue|ave|drive|dr|place|pl|crescent|terrace|circle|roundabout|by\s*road|cross\s*street|passage|walk|way|court|close|veediya|vidiya|para|paara|pala|pattu\s*maga|path)\.?$/i;
const NUMBERED_LANE_RE = /^(?:\d+(?:st|nd|rd|th)?\s+)?(?:lane|cross|street|road|avenue|block|stage|section|flat|scheme\s*\d+)\b/i;
const NON_SETTLEMENT_RE =
    /^(?:water\s*body|sea|ocean|lagoon|bay|river|tank|reservoir|wewa\s*only|forest\s*reserve|national\s*park|sanctuary|uninhabited|no\s*data|unknown|null|n\/a|-+|\d+)$/i;

function slugify(raw: string): string {
    return raw
        .toLowerCase()
        .normalize("NFKD")
        .replace(/[\u0300-\u036f]/g, "")
        .replace(/[^a-z0-9]+/g, "-")
        .replace(/^-+|-+$/g, "");
}

function cleanPlaceName(raw: string): string {
    return raw
        .replace(/\s+/g, " ")
        .replace(/^[\s\-–—.,;:]+|[\s\-–—.,;:]+$/g, "")
        .trim();
}

function cleanIndic(raw?: string | null): string | null {
    if (!raw) return null;
    const cleaned = raw.normalize("NFC").replace(/\s+/g, " ").trim();
    if (!cleaned || cleaned === "-" || cleaned === "NULL" || cleaned === "null") return null;
    return cleaned;
}

function parseTsv(filePath: string): Record<string, string>[] {
    const text = fs.readFileSync(filePath, "utf8");
    const lines = text.split(/\r?\n/);
    if (lines.length < 2) return [];
    const headers = lines[0].split("\t").map((h) => h.trim().replace(/^\uFEFF/, ""));
    const out: Record<string, string>[] = [];
    for (let i = 1; i < lines.length; i++) {
        const line = lines[i];
        if (!line) continue;
        const cols = line.split("\t");
        const row: Record<string, string> = {};
        for (let c = 0; c < headers.length; c++) {
            row[headers[c]] = (cols[c] ?? "").trim();
        }
        out.push(row);
    }
    return out;
}

function stripMohaPrefix(raw: string): string {
    let s = raw.trim();
    if (s.includes("/")) {
        const parts = s.split("/").map((p) => p.trim()).filter(Boolean);
        s = parts[parts.length - 1] || s;
    }
    return s.replace(/^\d+\s*:\s*/, "").trim();
}

function parseSriLankaCitiesSql(): Array<{
    name: string;
    nameSi: string | null;
    nameTa: string | null;
    district: CanonicalDistrict;
    postcode: string;
    lat: number;
    lon: number;
}> {
    const distSql = fs.readFileSync(path.join(CACHE_DIR, "srilanka-districts.sql"), "utf8");
    const distMap = new Map<number, CanonicalDistrict>();
    const distRe = /\((\d+),\s*\d+,\s*'([^']+)'/g;
    let dm: RegExpExecArray | null;
    while ((dm = distRe.exec(distSql)) !== null) {
        const id = Number(dm[1]);
        const canon = normalizeDistrictName(dm[2]);
        if (canon) distMap.set(id, canon);
    }

    const citiesSql = fs.readFileSync(path.join(CACHE_DIR, "srilanka-cities.sql"), "utf8");
    // Format: (id, district_id, 'name_en', 'name_si'|NULL, 'name_ta'|NULL, sub_en, sub_si, sub_ta, 'postcode'|NULL, lat|NULL, lon|NULL)
    const rowRe =
        /\((\d+),\s*(\d+),\s*'((?:\\'|[^'])*)',\s*(?:'((?:\\'|[^'])*)'|NULL),\s*(?:'((?:\\'|[^'])*)'|NULL),\s*(?:'(?:\\'|[^'])*'|NULL),\s*(?:'(?:\\'|[^'])*'|NULL),\s*(?:'(?:\\'|[^'])*'|NULL),\s*(?:'((?:\\'|[^'])*)'|NULL),\s*([-\d.]+|NULL),\s*([-\d.]+|NULL)\)/g;
    const out: Array<{
        name: string;
        nameSi: string | null;
        nameTa: string | null;
        district: CanonicalDistrict;
        postcode: string;
        lat: number;
        lon: number;
    }> = [];
    let cm: RegExpExecArray | null;
    while ((cm = rowRe.exec(citiesSql)) !== null) {
        const distId = Number(cm[2]);
        const district = distMap.get(distId);
        if (!district) continue;
        const name = cleanPlaceName(cm[3].replace(/\\'/g, "'"));
        const nameSi = cleanIndic(cm[4]?.replace(/\\'/g, "'"));
        const nameTa = cleanIndic(cm[5]?.replace(/\\'/g, "'"));
        const postcode = (cm[6] || "").trim();
        const lat = cm[7] === "NULL" ? NaN : Number(cm[7]);
        const lon = cm[8] === "NULL" ? NaN : Number(cm[8]);
        if (!name || !isValidSriLankaCoord(lat, lon)) continue;
        if (!isCoordInDistrictBbox(lat, lon, district)) continue;
        out.push({ name, nameSi, nameTa, district, postcode, lat, lon });
    }
    return out;
}

interface GeoPointFeature {
    name: string;
    nameSi: string | null;
    nameTa: string | null;
    altNames: string[];
    placeType: PlaceType;
    lat: number;
    lon: number;
    population: number;
    source: "geonames" | "osm" | "cities";
    districtHint?: CanonicalDistrict | null;
    isAdm3?: boolean;
}

function parseGeoNames(): GeoPointFeature[] {
    const filePath = path.join(CACHE_DIR, "geonames", "LK.txt");
    const lines = fs.readFileSync(filePath, "utf8").split(/\r?\n/);
    const out: GeoPointFeature[] = [];

    for (const line of lines) {
        if (!line) continue;
        const p = line.split("\t");
        if (p.length < 15) continue;
        const name = cleanPlaceName(p[1]);
        const altRaw = p[3] || "";
        const lat = Number(p[4]);
        const lon = Number(p[5]);
        const fClass = p[6];
        const fCode = p[7];
        const pop = Number(p[14]) || 0;

        if (!name || !isValidSriLankaCoord(lat, lon)) continue;

        let placeType: PlaceType | null = null;
        let isAdm3 = false;

        if (fClass === "P" && fCode !== "PPLQ" && fCode !== "PPLH") {
            if (fCode === "PPLC" || fCode === "PPLA" || fCode === "PPLA2" || pop >= 10000) {
                placeType = "TOWN";
            } else if (fCode === "PPLX") {
                placeType = "SUBURB";
            } else {
                placeType = "VILLAGE";
            }
        } else if (fClass === "A" && fCode === "ADM3") {
            placeType = "DS_DIVISION";
            isAdm3 = true;
        } else if (fClass === "L" && (fCode === "LCTY" || fCode === "AREA")) {
            placeType = "VILLAGE";
        } else if (fClass === "S" && /^EST/.test(fCode)) {
            placeType = "ESTATE";
        }

        if (!placeType) continue;

        let nameSi: string | null = null;
        let nameTa: string | null = null;
        const altNames: string[] = [];

        if (altRaw) {
            for (const rawAlt of altRaw.split(",")) {
                const a = rawAlt.trim();
                if (!a || a === name) continue;
                if (/[\u0D80-\u0DFF]/.test(a)) {
                    if (!nameSi) nameSi = cleanIndic(a);
                } else if (/[\u0B80-\u0BFF]/.test(a)) {
                    if (!nameTa) nameTa = cleanIndic(a);
                } else if (/^[A-Za-z0-9\s\-'.()\/]+$/.test(a) && a.length >= 3 && a.length <= 60) {
                    if (!altNames.includes(a)) altNames.push(a);
                }
            }
        }

        out.push({
            name,
            nameSi,
            nameTa,
            altNames: altNames.slice(0, 8),
            placeType,
            lat,
            lon,
            population: pop,
            source: "geonames",
            isAdm3,
        });
    }
    return out;
}

function parseOsmPlaces(): GeoPointFeature[] {
    const filePath = path.join(CACHE_DIR, "osm-places.json");
    if (!fs.existsSync(filePath)) return [];
    const data = JSON.parse(fs.readFileSync(filePath, "utf8")) as {
        elements?: Array<{
            lat?: number;
            lon?: number;
            center?: { lat: number; lon: number };
            tags?: Record<string, string>;
        }>;
    };
    const out: GeoPointFeature[] = [];
    for (const el of data.elements || []) {
        const lat = el.lat ?? el.center?.lat;
        const lon = el.lon ?? el.center?.lon;
        const tags = el.tags || {};
        if (typeof lat !== "number" || typeof lon !== "number" || !isValidSriLankaCoord(lat, lon)) continue;

        const rawEn = tags["name:en"] || tags.int_name || tags.name || "";
        const rawSi = tags["name:si"] || (/[\u0D80-\u0DFF]/.test(tags.name || "") ? tags.name : "");
        const rawTa = tags["name:ta"] || (/[\u0B80-\u0BFF]/.test(tags.name || "") ? tags.name : "");

        // Only accept entries with a clean Latin English name
        const name = cleanPlaceName(rawEn);
        if (!name || !/[A-Za-z]{2}/.test(name) || NON_SETTLEMENT_RE.test(name)) continue;

        const osmPlace = (tags.place || "").toLowerCase();
        let placeType: PlaceType = "VILLAGE";
        if (osmPlace === "city" || osmPlace === "town") placeType = "TOWN";
        else if (osmPlace === "suburb" || osmPlace === "neighbourhood" || osmPlace === "quarter")
            placeType = "SUBURB";
        else if (osmPlace === "hamlet" || osmPlace === "isolated_dwelling") placeType = "HAMLET";

        const altNames: string[] = [];
        for (const k of ["alt_name", "old_name", "official_name", "short_name"]) {
            const v = tags[k];
            if (v) {
                for (const part of v.split(";")) {
                    const clean = cleanPlaceName(part);
                    if (clean && clean !== name && /[A-Za-z]{2}/.test(clean) && !altNames.includes(clean)) {
                        altNames.push(clean);
                    }
                }
            }
        }
        const pop = Number((tags.population || "").replace(/[^0-9]/g, "")) || 0;

        out.push({
            name,
            nameSi: cleanIndic(rawSi),
            nameTa: cleanIndic(rawTa),
            altNames: altNames.slice(0, 6),
            placeType,
            lat,
            lon,
            population: pop,
            source: "osm",
        });
    }
    return out;
}

const TYPE_PRIORITY: Record<PlaceType, number> = {
    DS_DIVISION: 0,
    TOWN: 1,
    SUBURB: 2,
    GN_DIVISION: 3,
    VILLAGE: 4,
    HAMLET: 5,
    ESTATE: 6,
};

function assignNearestDsDivision(
    lat: number,
    lon: number,
    adm3List: Array<HdxAdminCentroid & { canonDistrict: CanonicalDistrict }>,
    districtHint?: CanonicalDistrict | null
): (HdxAdminCentroid & { canonDistrict: CanonicalDistrict }) | null {
    // First prefer ADM3 divisions whose bbox contains the point
    let best: (HdxAdminCentroid & { canonDistrict: CanonicalDistrict }) | null = null;
    let bestDist = Infinity;

    const candidates = districtHint
        ? adm3List.filter((a) => a.canonDistrict === districtHint)
        : adm3List;

    for (const ds of candidates) {
        const [minLat, minLon, maxLat, maxLon] = ds.bbox;
        const inBbox = lat >= minLat - 0.02 && lat <= maxLat + 0.02 && lon >= minLon - 0.02 && lon <= maxLon + 0.02;
        if (!inBbox && districtHint == null) continue;
        const d = haversineKm(lat, lon, ds.lat, ds.lon);
        const weighted = inBbox ? d : d + 50;
        if (weighted < bestDist) {
            bestDist = weighted;
            best = ds;
        }
    }

    if (!best) {
        for (const ds of adm3List) {
            const d = haversineKm(lat, lon, ds.lat, ds.lon);
            if (d < bestDist) {
                bestDist = d;
                best = ds;
            }
        }
    }
    return best;
}

function main() {
    console.log("=== Phase 1: Building Canonical Sri Lanka Places Dataset ===");

    const adm3Raw = JSON.parse(
        fs.readFileSync(path.join(CACHE_DIR, "hdx-adm3-centroids.json"), "utf8")
    ) as HdxAdminCentroid[];
    const adm4Raw = JSON.parse(
        fs.readFileSync(path.join(CACHE_DIR, "hdx-adm4-centroids.json"), "utf8")
    ) as HdxAdminCentroid[];
    const mohaGns = parseTsv(path.join(CACHE_DIR, "moha-gn.tsv"));
    const mohaVillages = parseTsv(path.join(CACHE_DIR, "moha-villages.tsv"));
    const geoFeatures = parseGeoNames();
    const osmFeatures = parseOsmPlaces();
    const citiesSql = parseSriLankaCitiesSql();

    console.log(
        `Loaded sources -> HDX ADM3: ${adm3Raw.length}, HDX ADM4: ${adm4Raw.length}, MOHA GN: ${mohaGns.length}, MOHA Villages: ${mohaVillages.length}, GeoNames: ${geoFeatures.length}, OSM: ${osmFeatures.length}, CitiesSQL: ${citiesSql.length}`
    );

    // Prepare ADM3 lookup (canonicalized districts)
    const adm3List: Array<HdxAdminCentroid & { canonDistrict: CanonicalDistrict; canonProvince: string }> = [];
    for (const a of adm3Raw) {
        const canonDistrict = normalizeDistrictName(a.district);
        if (!canonDistrict || !isValidSriLankaCoord(a.lat, a.lon)) continue;
        adm3List.push({
            ...a,
            name: cleanPlaceName(a.name),
            canonDistrict,
            canonProvince: DISTRICT_TO_PROVINCE[canonDistrict],
        });
    }

    // Index ADM4 by srcId and by (district + dsDivision + phonetic)
    const adm4BySrcId = new Map<string, HdxAdminCentroid & { canonDistrict: CanonicalDistrict }>();
    const adm4ByKey = new Map<string, HdxAdminCentroid & { canonDistrict: CanonicalDistrict }>();
    const adm4ByDistName = new Map<string, Array<HdxAdminCentroid & { canonDistrict: CanonicalDistrict }>>();
    const adm4All: Array<HdxAdminCentroid & { canonDistrict: CanonicalDistrict }> = [];

    for (const a of adm4Raw) {
        const canonDistrict = normalizeDistrictName(a.district);
        if (!canonDistrict || !isValidSriLankaCoord(a.lat, a.lon)) continue;
        const entry = { ...a, name: cleanPlaceName(a.name), canonDistrict };
        adm4All.push(entry);
        if (entry.srcId) {
            adm4BySrcId.set(entry.srcId.toUpperCase(), entry);
        }
        const pStrict = toSriLankanPhonetic(entry.name);
        const dsStrict = toSriLankanPhonetic(entry.dsDivision || "");
        if (pStrict) {
            adm4ByKey.set(`${canonDistrict}|${dsStrict}|${pStrict}`, entry);
            const dnKey = `${canonDistrict}|${pStrict}`;
            const list = adm4ByDistName.get(dnKey) || [];
            list.push(entry);
            adm4ByDistName.set(dnKey, list);
        }
    }

    // Build fast point index from OSM + CitiesSQL + GeoNames for upgrading GN/village centroids to EXACT_POINT
    const exactPointFeatures: GeoPointFeature[] = [
        ...osmFeatures,
        ...citiesSql.map((c) => ({
            name: c.name,
            nameSi: c.nameSi,
            nameTa: c.nameTa,
            altNames: [] as string[],
            placeType: "TOWN" as PlaceType,
            lat: c.lat,
            lon: c.lon,
            population: 0,
            source: "cities" as const,
            districtHint: c.district,
        })),
        ...geoFeatures,
    ];

    const pointByPhonetic = new Map<string, GeoPointFeature[]>();
    for (const pt of exactPointFeatures) {
        const keys = new Set<string>();
        const kMain = toSriLankanPhonetic(pt.name);
        if (kMain.length >= 3) keys.add(kMain);
        // Strip trailing " Division" for ADM3 match
        const strippedDiv = pt.name.replace(/\s+division$/i, "").trim();
        if (strippedDiv !== pt.name) {
            const kStripped = toSriLankanPhonetic(strippedDiv);
            if (kStripped.length >= 3) keys.add(kStripped);
        }
        for (const alt of pt.altNames) {
            const kAlt = toSriLankanPhonetic(alt);
            if (kAlt.length >= 3) keys.add(kAlt);
        }
        for (const k of keys) {
            const list = pointByPhonetic.get(k) || [];
            list.push(pt);
            pointByPhonetic.set(k, list);
        }
    }

    // Working place map keyed by dedup buckets
    const places: BuiltPlaceRecord[] = [];
    // Spatial-phonetic index: `${district}|${phoneticStrict}` -> indices into `places`
    const placedIndex = new Map<string, number[]>();
    // Cross-border phonetic index: `${phoneticStrict}` -> indices into `places` (prevents border duplicates like Pahala Bomiriya)
    const globalPhoneticIndex = new Map<string, number[]>();

    const registerPlace = (candidate: Omit<BuiltPlaceRecord, "slug" | "phoneticStrict" | "phoneticLoose">, maxMergeKm: number) => {
        const cleanName = cleanPlaceName(candidate.name);
        if (!cleanName || cleanName.length < 2 || !/[A-Za-z]{2}/.test(cleanName)) return;
        if (NON_SETTLEMENT_RE.test(cleanName)) return;
        if (!isValidSriLankaCoord(candidate.latitude, candidate.longitude)) return;

        const pStrict = toSriLankanPhonetic(cleanName);
        if (pStrict.length < 2) return;
        const pLoose = toSriLankanPhoneticLoose(pStrict);

        const tryMergeInto = (idx: number, distKm: number, sameDistrict: boolean): boolean => {
            const ex = places[idx];
            const sameDs =
                sameDistrict &&
                toSriLankanPhonetic(ex.dsDivision) === toSriLankanPhonetic(candidate.dsDivision);
            const dsSelfMatch =
                sameDs && (ex.placeType === "DS_DIVISION" || candidate.placeType === "DS_DIVISION");

            const allowedKm = dsSelfMatch
                ? 20.0
                : sameDs
                  ? Math.max(maxMergeKm, 4.5)
                  : sameDistrict
                    ? maxMergeKm
                    : 1.8; // Cross-border guard (e.g. Kelani River border villages)

            if (distKm > allowedKm) return false;

            // Merge into existing record, keeping richest metadata & best coordinate precision
            if (!ex.nameSi && candidate.nameSi) ex.nameSi = candidate.nameSi;
            if (!ex.nameTa && candidate.nameTa) ex.nameTa = candidate.nameTa;
            if (!ex.gnCode && candidate.gnCode) ex.gnCode = candidate.gnCode;
            if (candidate.population > ex.population) ex.population = candidate.population;
            if (TYPE_PRIORITY[candidate.placeType] < TYPE_PRIORITY[ex.placeType]) {
                ex.placeType = candidate.placeType;
            }
            if (candidate.indexable) ex.indexable = true;

            // Upgrade coordinate from DS/GN geometric centroid to actual populated EXACT_POINT
            const upgradeMaxKm = dsSelfMatch ? 20.0 : 8.0;
            if (
                candidate.coordPrecision === "EXACT_POINT" &&
                ex.coordPrecision !== "EXACT_POINT" &&
                distKm <= upgradeMaxKm
            ) {
                ex.latitude = Number(candidate.latitude.toFixed(6));
                ex.longitude = Number(candidate.longitude.toFixed(6));
                ex.coordPrecision = "EXACT_POINT";
            }

            // Merge alternate names
            if (
                cleanName.toLowerCase() !== ex.name.toLowerCase() &&
                !ex.altNames.some((a) => a.toLowerCase() === cleanName.toLowerCase())
            ) {
                ex.altNames.push(cleanName);
            }
            for (const alt of candidate.altNames) {
                if (
                    alt.toLowerCase() !== ex.name.toLowerCase() &&
                    !ex.altNames.some((a) => a.toLowerCase() === alt.toLowerCase())
                ) {
                    ex.altNames.push(alt);
                }
            }
            for (const src of candidate.sources) {
                if (!ex.sources.includes(src)) ex.sources.push(src);
            }
            return true;
        };

        const bucketKey = `${candidate.district}|${pStrict}`;
        const existingIndices = placedIndex.get(bucketKey);
        if (existingIndices) {
            for (const idx of existingIndices) {
                const ex = places[idx];
                const distKm = haversineKm(ex.latitude, ex.longitude, candidate.latitude, candidate.longitude);
                if (tryMergeInto(idx, distKm, true)) return;
            }
        }

        // Cross-border check for exact same name within 1.8 km (prevents river-border duplicates)
        const globalIndices = globalPhoneticIndex.get(pStrict);
        if (globalIndices) {
            for (const idx of globalIndices) {
                const ex = places[idx];
                if (ex.district === candidate.district) continue;
                const distKm = haversineKm(ex.latitude, ex.longitude, candidate.latitude, candidate.longitude);
                if (tryMergeInto(idx, distKm, false)) return;
            }
        }

        const idx = places.length;
        places.push({
            ...candidate,
            slug: "",
            name: cleanName,
            latitude: Number(candidate.latitude.toFixed(6)),
            longitude: Number(candidate.longitude.toFixed(6)),
            altNames: Array.from(new Set(candidate.altNames.filter((a) => a.toLowerCase() !== cleanName.toLowerCase()))),
            phoneticStrict: pStrict,
            phoneticLoose: pLoose,
        });
        const list = placedIndex.get(bucketKey) || [];
        list.push(idx);
        placedIndex.set(bucketKey, list);
        const gList = globalPhoneticIndex.get(pStrict) || [];
        gList.push(idx);
        globalPhoneticIndex.set(pStrict, gList);
    };

    // Helper: enrich a centroid with exact point + population + SI/TA from OSM/Cities/GeoNames within maxKm
    const findBestExactPointNear = (
        name: string,
        lat: number,
        lon: number,
        maxKm: number
    ): GeoPointFeature | null => {
        const key = toSriLankanPhonetic(name);
        const candidates = pointByPhonetic.get(key);
        if (!candidates) return null;
        let best: GeoPointFeature | null = null;
        let bestRank = Infinity;
        for (const c of candidates) {
            if (c.isAdm3) continue;
            const d = haversineKm(lat, lon, c.lat, c.lon);
            if (d > maxKm) continue;
            const srcBias = c.source === "osm" ? 0 : c.source === "cities" ? 1 : 2;
            const rank = srcBias * 10 + d;
            if (rank < bestRank) {
                bestRank = rank;
                best = c;
            }
        }
        return best;
    };

    // -------------------------------------------------------------------------
    // LAYER 1: 339 Official DS Divisions (HDX ADM3 + GeoNames ADM3 pop + MOHA names)
    // -------------------------------------------------------------------------
    const mohaDsNames = new Map<string, { si: string | null; ta: string | null }>();
    for (const v of mohaVillages) {
        const dist = normalizeDistrictName(v.district_en);
        const dsEn = cleanPlaceName(v.ds_division_en || "");
        if (!dist || !dsEn) continue;
        const k = `${dist}|${toSriLankanPhonetic(dsEn)}`;
        if (!mohaDsNames.has(k)) {
            mohaDsNames.set(k, {
                si: cleanIndic(v.ds_division_si),
                ta: cleanIndic(v.ds_division_ta),
            });
        }
    }

    for (const ds of adm3List) {
        const k = `${ds.canonDistrict}|${toSriLankanPhonetic(ds.name)}`;
        const mohaDs = mohaDsNames.get(k);
        // Check GeoNames ADM3 population match
        let pop = 0;
        const altNames: string[] = [];
        const gnHits = pointByPhonetic.get(toSriLankanPhonetic(ds.name)) || [];
        for (const g of gnHits) {
            if (g.isAdm3 && haversineKm(ds.lat, ds.lon, g.lat, g.lon) <= 25) {
                if (g.population > pop) pop = g.population;
                if (g.name.toLowerCase() !== ds.name.toLowerCase()) altNames.push(g.name);
                altNames.push(...g.altNames);
            }
        }
        registerPlace(
            {
                name: ds.name,
                nameSi: cleanIndic(ds.nameSi) || mohaDs?.si || null,
                nameTa: cleanIndic(ds.nameTa) || mohaDs?.ta || null,
                altNames,
                placeType: "DS_DIVISION",
                gnCode: null,
                dsDivision: ds.name,
                district: ds.canonDistrict,
                province: ds.canonProvince,
                latitude: ds.lat,
                longitude: ds.lon,
                coordPrecision: "DS_CENTROID",
                population: pop,
                indexable: true, // All DS divisions are Tier-1 indexable hubs!
                sources: ["hdx-adm3"],
            },
            3.0
        );
    }
    console.log(`After Layer 1 (DS Divisions): ${places.length} places`);

    // -------------------------------------------------------------------------
    // LAYER 2: All ~14,020 Official GN Divisions (HDX ADM4 + MOHA GN Registry)
    // -------------------------------------------------------------------------
    // Index MOHA GN metadata by life_code -> { nameEn, nameSi, nameTa, gnCode, district, dsDivision }
    const mohaGnByLifeCode = new Map<
        string,
        {
            lifeCode: string;
            srcId: string;
            gnCode: string;
            nameEn: string;
            nameSi: string | null;
            nameTa: string | null;
            district: CanonicalDistrict;
            dsDivision: string;
        }
    >();
    const mohaGnByKey = new Map<string, { nameSi: string | null; nameTa: string | null; gnCode: string }>();

    for (const row of mohaGns) {
        const lifeCode = row.life_code?.trim();
        const nameEn = cleanPlaceName(row.name_en || "");
        const district = normalizeDistrictName(row.district);
        const dsDivision = cleanPlaceName(stripMohaPrefix(row.ds_division || ""));
        if (!nameEn || !district) continue;
        const srcId = lifeCode ? `LK${lifeCode.replace(/-/g, "").toUpperCase()}` : "";
        const entry = {
            lifeCode: lifeCode || "",
            srcId,
            gnCode: (row.mpa_code || row.gn_code || "").trim(),
            nameEn,
            nameSi: cleanIndic(row.name_si),
            nameTa: cleanIndic(row.name_ta),
            district,
            dsDivision,
        };
        if (srcId) mohaGnByLifeCode.set(srcId, entry);
        mohaGnByKey.set(`${district}|${toSriLankanPhonetic(dsDivision)}|${toSriLankanPhonetic(nameEn)}`, {
            nameSi: entry.nameSi,
            nameTa: entry.nameTa,
            gnCode: entry.gnCode,
        });
    }

    const matchedMohaLifeCodes = new Set<string>();
    const gnCoordByLifeCode = new Map<
        string,
        { lat: number; lon: number; dsDivision: string; district: CanonicalDistrict; gnName: string; gnCode: string | null }
    >();

    // First register all 13,978 HDX ADM4 GN polygons enriched with MOHA trilingual names
    for (const gn of adm4All) {
        const srcKey = (gn.srcId || "").toUpperCase();
        const mohaMatch =
            (srcKey ? mohaGnByLifeCode.get(srcKey) : undefined) ||
            undefined;
        const keyLookup = mohaGnByKey.get(
            `${gn.canonDistrict}|${toSriLankanPhonetic(gn.dsDivision || "")}|${toSriLankanPhonetic(gn.name)}`
        );
        if (mohaMatch) matchedMohaLifeCodes.add(mohaMatch.srcId);

        const nameSi = mohaMatch?.nameSi || keyLookup?.nameSi || cleanIndic(gn.nameSi) || null;
        const nameTa = mohaMatch?.nameTa || keyLookup?.nameTa || cleanIndic(gn.nameTa) || null;
        const gnCode = mohaMatch?.gnCode || keyLookup?.gnCode || gn.gnCode || null;
        const dsDivision = cleanPlaceName(gn.dsDivision || mohaMatch?.dsDivision || gn.canonDistrict);

        const altNames: string[] = [];
        if (mohaMatch && mohaMatch.nameEn.toLowerCase() !== gn.name.toLowerCase()) {
            altNames.push(mohaMatch.nameEn);
        }

        const exactPt = findBestExactPointNear(gn.name, gn.lat, gn.lon, 5.0);
        const placeType: PlaceType =
            exactPt && (exactPt.placeType === "TOWN" || exactPt.placeType === "SUBURB")
                ? exactPt.placeType
                : "GN_DIVISION";

        if (srcKey) {
            gnCoordByLifeCode.set(srcKey, {
                lat: exactPt ? exactPt.lat : gn.lat,
                lon: exactPt ? exactPt.lon : gn.lon,
                dsDivision,
                district: gn.canonDistrict,
                gnName: gn.name,
                gnCode,
            });
        }

        registerPlace(
            {
                name: gn.name,
                nameSi: nameSi || exactPt?.nameSi || null,
                nameTa: nameTa || exactPt?.nameTa || null,
                altNames: [...altNames, ...(exactPt?.altNames || [])],
                placeType,
                gnCode,
                dsDivision,
                district: gn.canonDistrict,
                province: DISTRICT_TO_PROVINCE[gn.canonDistrict],
                latitude: exactPt ? exactPt.lat : gn.lat,
                longitude: exactPt ? exactPt.lon : gn.lon,
                coordPrecision: exactPt ? "EXACT_POINT" : "GN_CENTROID",
                population: exactPt?.population || 0,
                indexable: placeType === "TOWN" || (exactPt?.population || 0) >= 8000,
                sources: exactPt ? ["hdx-adm4", exactPt.source] : ["hdx-adm4"],
            },
            2.0
        );
    }

    // Add the ~4.5% MOHA GNs that didn't join by exact srcId (via name/DS/GeoNames match)
    let mohaGnFallbackAdded = 0;
    for (const [srcId, mgn] of mohaGnByLifeCode.entries()) {
        if (matchedMohaLifeCodes.has(srcId)) continue;
        const k1 = `${mgn.district}|${toSriLankanPhonetic(mgn.dsDivision)}|${toSriLankanPhonetic(mgn.nameEn)}`;
        const adm4Hit = adm4ByKey.get(k1);
        let lat: number | null = adm4Hit?.lat ?? null;
        let lon: number | null = adm4Hit?.lon ?? null;
        let precision: PlaceCoordPrecision = "GN_CENTROID";

        if (lat === null || lon === null) {
            // Try matching DS division centroid + nearby GeoNames/OSM point
            const dsMatch = adm3List.find(
                (a) =>
                    a.canonDistrict === mgn.district &&
                    toSriLankanPhonetic(a.name) === toSriLankanPhonetic(mgn.dsDivision)
            );
            if (dsMatch) {
                const exactPt = findBestExactPointNear(mgn.nameEn, dsMatch.lat, dsMatch.lon, 18.0);
                if (exactPt) {
                    lat = exactPt.lat;
                    lon = exactPt.lon;
                    precision = "EXACT_POINT";
                } else {
                    lat = dsMatch.lat;
                    lon = dsMatch.lon;
                    precision = "DS_CENTROID";
                }
            }
        }

        if (lat === null || lon === null) continue;
        gnCoordByLifeCode.set(srcId, {
            lat,
            lon,
            dsDivision: mgn.dsDivision || mgn.district,
            district: mgn.district,
            gnName: mgn.nameEn,
            gnCode: mgn.gnCode || null,
        });
        registerPlace(
            {
                name: mgn.nameEn,
                nameSi: mgn.nameSi,
                nameTa: mgn.nameTa,
                altNames: [],
                placeType: "GN_DIVISION",
                gnCode: mgn.gnCode || null,
                dsDivision: mgn.dsDivision || mgn.district,
                district: mgn.district,
                province: DISTRICT_TO_PROVINCE[mgn.district],
                latitude: lat,
                longitude: lon,
                coordPrecision: precision,
                population: 0,
                indexable: false,
                sources: ["moha-gn"],
            },
            2.0
        );
        mohaGnFallbackAdded++;
    }
    console.log(`After Layer 2 (GN Divisions, +${mohaGnFallbackAdded} MOHA fallback): ${places.length} places`);

    // -------------------------------------------------------------------------
    // LAYER 3: All Official MOHA Villages (~52,488 rows -> filtered & enriched!)
    // -------------------------------------------------------------------------
    let skippedStreets = 0;
    let skippedUnlocated = 0;
    let villagesUpgradedToExact = 0;

    // Also build a quick DS lookup by `${district}|${dsPhonetic}`
    const dsCentroidByKey = new Map<string, HdxAdminCentroid & { canonDistrict: CanonicalDistrict }>();
    for (const ds of adm3List) {
        dsCentroidByKey.set(`${ds.canonDistrict}|${toSriLankanPhonetic(ds.name)}`, ds);
    }

    for (const row of mohaVillages) {
        const villageEn = cleanPlaceName(row.village_en || "");
        if (!villageEn || villageEn.length < 2 || !/[A-Za-z]{2}/.test(villageEn)) continue;
        if (NON_SETTLEMENT_RE.test(villageEn)) continue;
        // Filter out urban street/lane/mawatha rows (e.g. "Lotus Rd", "1st Lane", "York Street")
        if (URBAN_STREET_RE.test(villageEn) || NUMBERED_LANE_RE.test(villageEn)) {
            skippedStreets++;
            continue;
        }

        const district = normalizeDistrictName(row.district_en);
        if (!district) continue;
        const dsEn = cleanPlaceName(row.ds_division_en || "") || district;
        const gnEn = cleanPlaceName(row.gn_division_en || "");
        const locCode = (row.location_code || "").trim();
        const srcId = locCode ? `LK${locCode.replace(/-/g, "").toUpperCase()}` : "";

        let anchorLat: number | null = null;
        let anchorLon: number | null = null;
        let precision: PlaceCoordPrecision = "GN_CENTROID";
        let gnCode: string | null = (row.old_gnd_number || "").trim() || null;

        const gnAnchor =
            (srcId ? gnCoordByLifeCode.get(srcId) : undefined) ||
            adm4ByKey.get(`${district}|${toSriLankanPhonetic(dsEn)}|${toSriLankanPhonetic(gnEn)}`);

        if (gnAnchor) {
            anchorLat = gnAnchor.lat;
            anchorLon = gnAnchor.lon;
            if (!gnCode && "gnCode" in gnAnchor && gnAnchor.gnCode) gnCode = gnAnchor.gnCode;
        } else {
            const dsAnchor = dsCentroidByKey.get(`${district}|${toSriLankanPhonetic(dsEn)}`);
            if (dsAnchor) {
                anchorLat = dsAnchor.lat;
                anchorLon = dsAnchor.lon;
                precision = "DS_CENTROID";
            }
        }

        if (anchorLat === null || anchorLon === null) {
            skippedUnlocated++;
            continue;
        }

        // Try upgrading GN centroid to exact village point within 8 km of its parent GN division
        const exactPt = findBestExactPointNear(villageEn, anchorLat, anchorLon, 8.0);
        if (exactPt) {
            anchorLat = exactPt.lat;
            anchorLon = exactPt.lon;
            precision = "EXACT_POINT";
            villagesUpgradedToExact++;
        }

        const placeType: PlaceType = /\bestate\b/i.test(villageEn)
            ? "ESTATE"
            : exactPt?.placeType === "TOWN" || exactPt?.placeType === "SUBURB"
              ? exactPt.placeType
              : "VILLAGE";

        registerPlace(
            {
                name: villageEn,
                nameSi: cleanIndic(row.village_si) || exactPt?.nameSi || null,
                nameTa: cleanIndic(row.village_ta) || exactPt?.nameTa || null,
                altNames: exactPt?.altNames || [],
                placeType,
                gnCode,
                dsDivision: dsEn,
                district,
                province: DISTRICT_TO_PROVINCE[district],
                latitude: anchorLat,
                longitude: anchorLon,
                coordPrecision: precision,
                population: exactPt?.population || 0,
                indexable: placeType === "TOWN" || (exactPt?.population || 0) >= 8000,
                sources: exactPt ? ["moha-village", exactPt.source] : ["moha-village"],
            },
            2.5
        );
    }
    console.log(
        `After Layer 3 (MOHA Villages, skippedStreets=${skippedStreets}, skippedUnlocated=${skippedUnlocated}, exactUpgrades=${villagesUpgradedToExact}): ${places.length} places`
    );

    // -------------------------------------------------------------------------
    // LAYER 4: Unique Additional Settlements from OSM + CitiesSQL + GeoNames
    // (Captures hamlets, estates, and alternate-named villages missing from MOHA!)
    // -------------------------------------------------------------------------
    let layer4Added = 0;
    const beforeLayer4 = places.length;

    for (const pt of exactPointFeatures) {
        if (pt.isAdm3) continue;
        if (URBAN_STREET_RE.test(pt.name) || NUMBERED_LANE_RE.test(pt.name)) continue;

        const ds = assignNearestDsDivision(pt.lat, pt.lon, adm3List, pt.districtHint ?? null);
        if (!ds) continue;

        const before = places.length;
        registerPlace(
            {
                name: pt.name,
                nameSi: pt.nameSi,
                nameTa: pt.nameTa,
                altNames: pt.altNames,
                placeType: pt.placeType,
                gnCode: null,
                dsDivision: ds.name,
                district: ds.canonDistrict,
                province: normalizeProvinceName(ds.province, ds.canonDistrict),
                latitude: pt.lat,
                longitude: pt.lon,
                coordPrecision: "EXACT_POINT",
                population: pt.population,
                indexable: pt.placeType === "TOWN" || pt.population >= 8000,
                sources: [pt.source],
            },
            3.5
        );
        if (places.length > before) layer4Added++;
    }
    console.log(`After Layer 4 (+${layer4Added} unique OSM/GeoNames/Cities places, from ${beforeLayer4}): ${places.length} places`);

    // -------------------------------------------------------------------------
    // Refine `indexable` flag: don't duplicate existing exact Post Office names as indexable town hubs
    // (DS Divisions remain indexable because they represent entire multi-village regions like Karachchi)
    // -------------------------------------------------------------------------
    const enrichedOfficesPath = path.join(process.cwd(), "src", "data", "offices-enriched.json");
    const officePhoneticSet = new Set<string>();
    if (fs.existsSync(enrichedOfficesPath)) {
        const offices = JSON.parse(fs.readFileSync(enrichedOfficesPath, "utf8")) as Array<{ name: string }>;
        for (const o of offices) {
            officePhoneticSet.add(toSriLankanPhonetic(o.name));
        }
    }
    for (const p of places) {
        if (p.placeType !== "DS_DIVISION" && p.indexable) {
            if (officePhoneticSet.has(p.phoneticStrict)) {
                p.indexable = false;
            }
        }
    }

    // -------------------------------------------------------------------------
    // Assign deterministic, collision-free slugs
    // -------------------------------------------------------------------------
    // Sort stably before slug assignment so slugs never drift between runs
    places.sort((a, b) => {
        if (TYPE_PRIORITY[a.placeType] !== TYPE_PRIORITY[b.placeType]) {
            return TYPE_PRIORITY[a.placeType] - TYPE_PRIORITY[b.placeType];
        }
        const byDist = a.district.localeCompare(b.district);
        if (byDist !== 0) return byDist;
        const byName = a.name.localeCompare(b.name);
        if (byName !== 0) return byName;
        return a.dsDivision.localeCompare(b.dsDivision);
    });

    const usedSlugs = new Set<string>();
    for (const p of places) {
        const baseName = slugify(p.name) || "place";
        const distSlug = slugify(p.district);
        const dsSlug = slugify(p.dsDivision);
        let slug = `${baseName}-${distSlug}`;
        if (usedSlugs.has(slug)) {
            const withDs = dsSlug && dsSlug !== distSlug ? `${baseName}-${dsSlug}-${distSlug}` : `${baseName}-${distSlug}-2`;
            slug = withDs;
            let counter = 2;
            while (usedSlugs.has(slug)) {
                slug = `${withDs}-${counter++}`;
            }
        }
        usedSlugs.add(slug);
        p.slug = slug;
    }

    // -------------------------------------------------------------------------
    // QA Report & Spot Checks
    // -------------------------------------------------------------------------
    const byType: Record<string, number> = {};
    const byDistrict: Record<string, number> = {};
    const byPrecision: Record<string, number> = {};
    let withSi = 0;
    let withTa = 0;
    let indexableCount = 0;
    let outOfBounds = 0;

    for (const p of places) {
        byType[p.placeType] = (byType[p.placeType] || 0) + 1;
        byDistrict[p.district] = (byDistrict[p.district] || 0) + 1;
        byPrecision[p.coordPrecision] = (byPrecision[p.coordPrecision] || 0) + 1;
        if (p.nameSi) withSi++;
        if (p.nameTa) withTa++;
        if (p.indexable) indexableCount++;
        if (!isValidSriLankaCoord(p.latitude, p.longitude)) outOfBounds++;
    }

    const spotChecks = ["Karachchi", "Thunukkai", "Bambarakanda", "Pahala Bomiriya", "Medagama", "Udugampola"];
    const spotResults: Record<string, unknown> = {};
    for (const q of spotChecks) {
        const qp = toSriLankanPhonetic(q);
        spotResults[q] = places
            .filter((p) => p.phoneticStrict === qp)
            .slice(0, 5)
            .map((p) => ({
                slug: p.slug,
                name: p.name,
                nameSi: p.nameSi,
                nameTa: p.nameTa,
                type: p.placeType,
                ds: p.dsDivision,
                district: p.district,
                lat: p.latitude,
                lon: p.longitude,
                precision: p.coordPrecision,
                indexable: p.indexable,
            }));
    }

    const report = {
        generatedAt: new Date().toISOString(),
        totalPlaces: places.length,
        withSinhala: withSi,
        withTamil: withTa,
        indexablePages: indexableCount,
        outOfBounds,
        byType,
        byPrecision,
        byDistrict,
        spotChecks: spotResults,
    };

    const outRawPath = path.join(CACHE_DIR, "sri-lanka-places-raw.json");
    fs.writeFileSync(outRawPath, JSON.stringify(places), "utf8");
    fs.writeFileSync(
        path.join(process.cwd(), "scripts", "places-build-report.json"),
        JSON.stringify(report, null, 2),
        "utf8"
    );

    console.log("\n=== Phase 1 Build Summary ===");
    console.log(JSON.stringify({ ...report, byDistrict: undefined }, null, 2));
    console.log("Districts covered:", Object.keys(byDistrict).length, "/ 25");
}

main();
