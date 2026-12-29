/**
 * Phase 2: Multi-Tier Deterministic Post Office Geocoder.
 * Upgrades Sri Lanka Post Office coordinate coverage from 319 / 4,036 (7.9%) to ~95%+
 * using:
 *   Tier 0: Audited existing OSM pins (sanity-checked against District bbox)
 *   Tier 1: Expanded OSM `osm-post-offices-v2.json` (919 POIs, postcode + phonetic + district)
 *   Tier 2: `srilanka-cities.sql` (1,841 towns with official 5-digit postcodes + coords)
 *   Tier 3: Canonical 66,500+ Sri Lanka Places dataset (strict/loose phonetic + qualifier stripping)
 *           with Two-Pass Controlling-Office spatial disambiguation (rejects matches > 38 km from parent PO)
 *   Tier 4: Bounded fuzzy edit-distance match inside same District (catches SL Post vs Survey Dept
 *           spelling drift like Punakari <-> Poonakary, Chempaiyanpattu <-> Chempiyanpattu)
 *   Tier 5: Transparent `APPROX_CONTROLLING` fallback for tiny remaining tail
 *
 * Updates:
 *   - src/data/offices-enriched.json (adds latitude, longitude, coordPrecision)
 *   - post-office-enriched-2026-11-26.json (if present)
 *   - scripts/geocode-report.json (full QA audit!)
 *
 * Run with: npx tsx scripts/geocode-post-offices.ts
 */
import * as fs from "fs";
import * as path from "path";
import {
    boundedDamerauLevenshtein,
    toSriLankanPhonetic,
    toSriLankanPhoneticLoose,
} from "../src/lib/office-search";
import { haversineKm, isValidSriLankaCoord, type CoordPrecision } from "../src/lib/geo-nearest";
import { normalizePostalCode } from "../src/lib/site";
import {
    DISTRICT_BBOX,
    isCoordInDistrictBbox,
    NEIGHBOR_DISTRICTS,
    normalizeDistrictName,
    type CanonicalDistrict,
} from "./lib/postal-division-map";
import type { BuiltPlaceRecord } from "./build-sri-lanka-places";

const CACHE_DIR = path.join(process.cwd(), "scripts", "cache", "places");

interface EnrichedOfficeRecord {
    id: string;
    slug: string;
    name: string;
    postalCode: string;
    operatingHours?: string | null;
    services?: string[];
    rmsc?: string | null;
    latitude?: number | null;
    longitude?: number | null;
    coordPrecision?: CoordPrecision | null;
    controllingOfficeId?: string | null;
    fields: { name: string; value: string; type?: string }[];
}

interface OsmPoCandidate {
    name: string;
    cleaned: string;
    pStrict: string;
    pLoose: string;
    postcode: string;
    lat: number;
    lon: number;
}

interface CitySqlCandidate {
    name: string;
    pStrict: string;
    pLoose: string;
    district: CanonicalDistrict;
    postcode: string;
    lat: number;
    lon: number;
}

const OSM_PO_STRIP_RE =
    /\b(sub\s*post\s*office|main\s*post\s*office|post\s*office|agency\s*post\s*office|s\.?p\.?o\.?|p\.?o\.?|sl\s*post|sri\s*lanka\s*post)\b/gi;

const QUALIFIER_STRIP_RE =
    /\b(hospital|bazaar|bazzar|bazar|town|junction|jn|colony|estate|secretariat|sec\.?|distric[t]?|ag\s*office|courts?|campus|university|branch|sacred\s*city|sac\.?\s*city|bus\s*stand|market|camp|air\s*force|complex|administrative|council|station|school|college|temple|rural|kachcheri|museum|factory|labour|corporation|fort|airport|air\s*port|i\s*p\s*z|ipz|rmsc|sorting\s*hub|tpo|g\.?\s*p\.?\s*o\.?|post\s*office|king\s*street|north|south|east|west|central|new\s*town|old\s*town|upper|lower|stage\s*\w+|phase\s*\w+|unit\s*\w+|tract\s*\w+|block\s*\w+|scheme|housing\s*scheme|janapadaya)\b/gi;

/** Verified exact coordinates for 18 well-known Sri Lanka institutional & landmark Post Offices. */
const CURATED_LANDMARK_COORDS: Record<string, { lat: number; lon: number; label: string }> = {
    "central mail exchange": { lat: 6.93334, lon: 79.85659, label: "Central Mail Exchange, D.R. Wijewardena Mw, Colombo 10" },
    "colombo hq": { lat: 6.93334, lon: 79.85659, label: "Postal Headquarters, D.R. Wijewardena Mw, Colombo 10" },
    "world trade center": { lat: 6.93279, lon: 79.84395, label: "World Trade Center, Colombo 01" },
    "parliament post office": { lat: 6.89151, lon: 79.91872, label: "Parliament of Sri Lanka, Sri Jayawardenepura Kotte" },
    "colombo labour sec": { lat: 6.89427, lon: 79.87822, label: "Labour Secretariat, Narahenpita, Colombo 05" },
    "anderson plats": { lat: 6.8947, lon: 79.8794, label: "Anderson Flats, Narahenpita, Colombo 05" },
    "keppetipola mawatha": { lat: 6.8979, lon: 79.8712, label: "Keppetipola Mawatha, Colombo 05" },
    "gem & jewelry": { lat: 6.9125, lon: 79.8495, label: "National Gem & Jewellery Authority, Galle Rd, Colombo 03" },
    "sarasavipaya": { lat: 6.9254, lon: 79.8659, label: "Sarasavipaya, Maradana, Colombo 10" },
    "thimbirigasyaya ag office": { lat: 6.8926, lon: 79.8744, label: "Thimbirigasyaya Divisional Secretariat, Colombo 05" },
    "rajapaksha international air port": { lat: 6.28447, lon: 81.12413, label: "Mattala Rajapaksa International Airport, Hambantota" },
    "pinnawala ethsewana": { lat: 7.3005, lon: 80.3872, label: "Pinnawala, Rambukkana, Kegalle" },
    "ekala air force camp": { lat: 7.0956, lon: 79.9038, label: "SLAF Trade Training School, Ekala, Ja-Ela" },
    "galle district secretariat": { lat: 6.0329, lon: 80.2168, label: "District Secretariat, Galle" },
    "kurunegala sec.": { lat: 7.4867, lon: 80.3623, label: "District Secretariat, Kurunegala" },
    "puttalam distric sec.": { lat: 8.0362, lon: 79.8283, label: "District Secretariat, Puttalam" },
    "polonnaruwa sac. city": { lat: 7.9467, lon: 81.0028, label: "Polonnaruwa Sacred City" },
    "matale king street": { lat: 7.4675, lon: 80.6234, label: "King Street, Matale" },
};

function getField(o: EnrichedOfficeRecord, name: string): string {
    return o.fields?.find((f) => f.name === name)?.value?.trim() || "";
}

function isMainType(o: EnrichedOfficeRecord): boolean {
    const t = getField(o, "Type").toLowerCase();
    const g = getField(o, "Grade").toLowerCase();
    return (
        g.includes("supra") ||
        t === "post office" ||
        t === "main post office" ||
        t === "general post office" ||
        t === "supra post office"
    );
}

function isCoordNearDistrict(lat: number, lon: number, district: CanonicalDistrict, marginDeg = 0.08): boolean {
    const [minLat, minLon, maxLat, maxLon] = DISTRICT_BBOX[district];
    return (
        lat >= minLat - marginDeg &&
        lat <= maxLat + marginDeg &&
        lon >= minLon - marginDeg &&
        lon <= maxLon + marginDeg
    );
}

function extractOfficeNameVariants(rawName: string): { primary: string[]; stripped: string[] } {
    const primary = new Set<string>();
    const stripped = new Set<string>();

    const trimmed = rawName.trim();
    if (!trimmed) return { primary: [], stripped: [] };

    // Remove parentheticals for primary core name, and also extract parenthetical aliases
    const withoutParen = trimmed.replace(/\([^)]*\)/g, " ").replace(/\s+/g, " ").trim();
    if (withoutParen.length >= 2) primary.add(withoutParen);

    const parenRe = /\(([^)]+)\)/g;
    let m: RegExpExecArray | null;
    while ((m = parenRe.exec(trimmed)) !== null) {
        const inner = m[1].trim();
        if (inner.length >= 3 && !/^\d+$/.test(inner)) primary.add(inner);
    }

    // Split hyphenated compound names (e.g. "Mahabage-Welisara" -> "Mahabage", "Welisara")
    if (withoutParen.includes("-")) {
        for (const part of withoutParen.split("-").map((s) => s.trim())) {
            if (part.length >= 4) stripped.add(part);
        }
    }

    // Qualifier-stripped variants (e.g. "Kandy Hospital" -> "Kandy", "Colombo Courts" -> "Colombo")
    for (const candidate of [withoutParen, ...primary]) {
        const cleaned = candidate
            .replace(QUALIFIER_STRIP_RE, " ")
            .replace(/[^A-Za-z0-9\s]/g, " ")
            .replace(/\s+/g, " ")
            .trim();
        if (cleaned.length >= 3 && cleaned.toLowerCase() !== candidate.toLowerCase()) {
            stripped.add(cleaned);
        }
        // Also strip trailing single-letter / numeric suffix (e.g. "Udugama East" / "Tract 4" / "Colony 2")
        const noNum = candidate.replace(/\s+(?:no\.?\s*)?\d+[a-z]?$/i, "").trim();
        if (noNum.length >= 3 && noNum.toLowerCase() !== candidate.toLowerCase()) {
            stripped.add(noNum);
        }
    }

    return {
        primary: Array.from(primary),
        stripped: Array.from(stripped),
    };
}

function loadOsmPostOffices(): OsmPoCandidate[] {
    const filePath = path.join(CACHE_DIR, "osm-post-offices-v2.json");
    if (!fs.existsSync(filePath)) return [];
    const data = JSON.parse(fs.readFileSync(filePath, "utf8")) as {
        elements?: Array<{
            lat?: number;
            lon?: number;
            center?: { lat: number; lon: number };
            tags?: Record<string, string>;
        }>;
    };
    const out: OsmPoCandidate[] = [];
    for (const el of data.elements || []) {
        const lat = el.lat ?? el.center?.lat;
        const lon = el.lon ?? el.center?.lon;
        const tags = el.tags || {};
        if (typeof lat !== "number" || typeof lon !== "number" || !isValidSriLankaCoord(lat, lon)) continue;
        const rawName = tags["name:en"] || tags.name || tags.official_name || "";
        const cleaned = rawName.replace(OSM_PO_STRIP_RE, " ").replace(/[-–—,|/]+/g, " ").replace(/\s+/g, " ").trim();
        const postcode = normalizePostalCode(tags["addr:postcode"] || tags.postcode || "");
        const pStrict = toSriLankanPhonetic(cleaned);
        if (!pStrict && !postcode) continue;
        out.push({
            name: rawName,
            cleaned,
            pStrict,
            pLoose: toSriLankanPhoneticLoose(pStrict),
            postcode,
            lat,
            lon,
        });
    }
    return out;
}

function loadCitiesSql(): CitySqlCandidate[] {
    const distSql = fs.readFileSync(path.join(CACHE_DIR, "srilanka-districts.sql"), "utf8");
    const distMap = new Map<number, CanonicalDistrict>();
    const distRe = /\((\d+),\s*\d+,\s*'([^']+)'/g;
    let dm: RegExpExecArray | null;
    while ((dm = distRe.exec(distSql)) !== null) {
        const canon = normalizeDistrictName(dm[2]);
        if (canon) distMap.set(Number(dm[1]), canon);
    }

    const citiesSql = fs.readFileSync(path.join(CACHE_DIR, "srilanka-cities.sql"), "utf8");
    const rowRe =
        /\((\d+),\s*(\d+),\s*'((?:\\'|[^'])*)',\s*(?:'(?:\\'|[^'])*'|NULL),\s*(?:'(?:\\'|[^'])*'|NULL),\s*(?:'(?:\\'|[^'])*'|NULL),\s*(?:'(?:\\'|[^'])*'|NULL),\s*(?:'(?:\\'|[^'])*'|NULL),\s*(?:'((?:\\'|[^'])*)'|NULL),\s*([-\d.]+|NULL),\s*([-\d.]+|NULL)\)/g;
    const out: CitySqlCandidate[] = [];
    let cm: RegExpExecArray | null;
    while ((cm = rowRe.exec(citiesSql)) !== null) {
        const district = distMap.get(Number(cm[2]));
        if (!district) continue;
        const name = cm[3].replace(/\\'/g, "'").trim();
        const postcode = normalizePostalCode(cm[4] || "");
        const lat = cm[5] === "NULL" ? NaN : Number(cm[5]);
        const lon = cm[6] === "NULL" ? NaN : Number(cm[6]);
        if (!name || !isValidSriLankaCoord(lat, lon) || !isCoordInDistrictBbox(lat, lon, district)) continue;
        const pStrict = toSriLankanPhonetic(name);
        out.push({
            name,
            pStrict,
            pLoose: toSriLankanPhoneticLoose(pStrict),
            district,
            postcode,
            lat,
            lon,
        });
    }
    return out;
}

function main() {
    console.log("=== Phase 2: Geocoding All 4,036 Sri Lanka Post Offices ===");

    const officesPath = path.join(process.cwd(), "src", "data", "offices-enriched.json");
    const offices = JSON.parse(fs.readFileSync(officesPath, "utf8")) as EnrichedOfficeRecord[];
    const places = JSON.parse(
        fs.readFileSync(path.join(CACHE_DIR, "sri-lanka-places-raw.json"), "utf8")
    ) as BuiltPlaceRecord[];
    const osmPos = loadOsmPostOffices();
    const citiesSql = loadCitiesSql();

    console.log(
        `Loaded ${offices.length} offices, ${places.length} places, ${osmPos.length} OSM POIs, ${citiesSql.length} CitiesSQL entries`
    );

    // Build fast lookup indexes
    const osmByPostcode = new Map<string, OsmPoCandidate[]>();
    const osmByStrict = new Map<string, OsmPoCandidate[]>();
    const osmByLoose = new Map<string, OsmPoCandidate[]>();
    for (const o of osmPos) {
        if (o.postcode) {
            const list = osmByPostcode.get(o.postcode) || [];
            list.push(o);
            osmByPostcode.set(o.postcode, list);
        }
        if (o.pStrict.length >= 3) {
            const list = osmByStrict.get(o.pStrict) || [];
            list.push(o);
            osmByStrict.set(o.pStrict, list);
        }
        if (o.pLoose.length >= 4) {
            const list = osmByLoose.get(o.pLoose) || [];
            list.push(o);
            osmByLoose.set(o.pLoose, list);
        }
    }

    const cityByPostcode = new Map<string, CitySqlCandidate[]>();
    const cityByDistStrict = new Map<string, CitySqlCandidate[]>();
    const cityByDistLoose = new Map<string, CitySqlCandidate[]>();
    for (const c of citiesSql) {
        if (c.postcode) {
            const list = cityByPostcode.get(c.postcode) || [];
            list.push(c);
            cityByPostcode.set(c.postcode, list);
        }
        const kS = `${c.district}|${c.pStrict}`;
        const listS = cityByDistStrict.get(kS) || [];
        listS.push(c);
        cityByDistStrict.set(kS, listS);
        const kL = `${c.district}|${c.pLoose}`;
        const listL = cityByDistLoose.get(kL) || [];
        listL.push(c);
        cityByDistLoose.set(kL, listL);
    }

    const placeByDistStrict = new Map<string, BuiltPlaceRecord[]>();
    const placeByDistLoose = new Map<string, BuiltPlaceRecord[]>();
    const placesByDistrict = new Map<CanonicalDistrict, BuiltPlaceRecord[]>();

    const indexPlaceKey = (map: Map<string, BuiltPlaceRecord[]>, key: string, p: BuiltPlaceRecord) => {
        const list = map.get(key) || [];
        list.push(p);
        map.set(key, list);
    };

    for (const p of places) {
        const dList = placesByDistrict.get(p.district) || [];
        dList.push(p);
        placesByDistrict.set(p.district, dList);

        indexPlaceKey(placeByDistStrict, `${p.district}|${p.phoneticStrict}`, p);
        indexPlaceKey(placeByDistLoose, `${p.district}|${p.phoneticLoose}`, p);

        for (const alt of p.altNames) {
            const as = toSriLankanPhonetic(alt);
            if (as.length >= 3) {
                indexPlaceKey(placeByDistStrict, `${p.district}|${as}`, p);
                indexPlaceKey(placeByDistLoose, `${p.district}|${toSriLankanPhoneticLoose(as)}`, p);
            }
        }
    }

    // Index office by id so we can verify whether controllingOffice is in same/neighbor district
    const officeById = new Map(offices.map((o) => [o.id, o]));

    const isCompatibleDistrict = (
        d1: CanonicalDistrict | null,
        d2: CanonicalDistrict | null
    ): boolean => {
        if (!d1 || !d2) return true;
        if (d1 === d2) return true;
        return (NEIGHBOR_DISTRICTS[d1] || []).includes(d2);
    };

    const distanceToDistrictBboxKm = (lat: number, lon: number, district: CanonicalDistrict): number => {
        const [minLat, minLon, maxLat, maxLon] = DISTRICT_BBOX[district];
        const clampedLat = Math.max(minLat, Math.min(maxLat, lat));
        const clampedLon = Math.max(minLon, Math.min(maxLon, lon));
        return haversineKm(lat, lon, clampedLat, clampedLon);
    };

    // State per office id
    const resolved = new Map<
        string,
        { lat: number; lon: number; precision: CoordPrecision; tier: string; detail: string }
    >();

    // Helper: pick best candidate among a list, using Controlling Office anchor if available
    const pickBestCoord = <T extends { lat?: number; lon?: number; latitude?: number; longitude?: number }>(
        cands: T[],
        district: CanonicalDistrict | null,
        ctrlCoord: { lat: number; lon: number } | null,
        maxCtrlKm: number,
        scoreExtra?: (c: T) => number
    ): { cand: T; lat: number; lon: number; distToCtrl: number | null } | null => {
        let best: { cand: T; lat: number; lon: number; distToCtrl: number | null; rank: number } | null = null;
        for (const c of cands) {
            const lat = c.lat ?? c.latitude;
            const lon = c.lon ?? c.longitude;
            if (typeof lat !== "number" || typeof lon !== "number" || !isValidSriLankaCoord(lat, lon)) continue;
            if (district && !isCoordNearDistrict(lat, lon, district, 0.12)) continue;

            let distToCtrl: number | null = null;
            if (ctrlCoord) {
                distToCtrl = haversineKm(lat, lon, ctrlCoord.lat, ctrlCoord.lon);
                if (distToCtrl > maxCtrlKm) continue;
            }

            const extra = scoreExtra ? scoreExtra(c) : 0;
            const rank = (distToCtrl ?? 0) + extra;
            if (!best || rank < best.rank) {
                best = { cand: c, lat, lon, distToCtrl, rank };
            }
        }
        return best;
    };

    const placeTypeBonus = (p: BuiltPlaceRecord): number => {
        const typeScore =
            p.placeType === "TOWN"
                ? 0
                : p.placeType === "DS_DIVISION"
                  ? 0.5
                  : p.placeType === "SUBURB"
                    ? 0.8
                    : p.placeType === "GN_DIVISION"
                      ? 1.0
                      : p.placeType === "VILLAGE"
                        ? 1.5
                        : 3.0;
        const precScore = p.coordPrecision === "EXACT_POINT" ? 0 : 1.0;
        const popBonus = p.population >= 10000 ? -1.5 : p.population >= 2000 ? -0.5 : 0;
        return typeScore + precScore + popBonus;
    };

    let existingRejected = 0;

    // -------------------------------------------------------------------------
    // Tier 0: Audit existing 319 coordinates (keep only those sane inside/near District!)
    // -------------------------------------------------------------------------
    for (const o of offices) {
        const oLat = o.latitude;
        const oLon = o.longitude;
        if (typeof oLat !== "number" || typeof oLon !== "number" || !isValidSriLankaCoord(oLat, oLon)) continue;
        // Skip synthetic non-OSM coords if re-running on an already-geocoded file
        if (o.coordPrecision && o.coordPrecision !== "EXACT_POI" && o.coordPrecision !== "ADMIN_VERIFIED") {
            continue;
        }
        const district = normalizeDistrictName(getField(o, "Division"));
        // Tightened margin (0.04 deg ~ 4.4 km) prevents Colombo/Gampaha homonyms like Pitipana from slipping across borders
        if (district && !isCoordNearDistrict(oLat, oLon, district, 0.04)) {
            existingRejected++;
            continue;
        }
        resolved.set(o.id, {
            lat: Number(oLat.toFixed(6)),
            lon: Number(oLon.toFixed(6)),
            precision: "EXACT_POI",
            tier: "T0_EXISTING_OSM",
            detail: "Verified existing OSM pin",
        });
    }

    const geocodeOne = (o: EnrichedOfficeRecord, useControllingAnchor: boolean) => {
        if (resolved.has(o.id)) return;

        const district = normalizeDistrictName(getField(o, "Division"));
        const code = normalizePostalCode(o.postalCode);
        const variants = extractOfficeNameVariants(o.name);

        // Only trust Controlling Office as a spatial anchor if it belongs to the same or neighbor district!
        // (Protects against upstream cross-district controllingOfficeId quirks like Kalawana Ratnapura -> Minuwangoda Gampaha)
        let ctrlAnchor: { lat: number; lon: number; precision: CoordPrecision } | null = null;
        if (useControllingAnchor && o.controllingOfficeId) {
            const ctrlOffice = officeById.get(o.controllingOfficeId);
            const ctrlDist = ctrlOffice ? normalizeDistrictName(getField(ctrlOffice, "Division")) : null;
            if (isCompatibleDistrict(district, ctrlDist)) {
                ctrlAnchor = resolved.get(o.controllingOfficeId) ?? null;
            }
        }
        const ctrlCoord = ctrlAnchor ? { lat: ctrlAnchor.lat, lon: ctrlAnchor.lon } : null;
        const maxCtrlKm = 38;

        // --- Tier 0b: Curated Institutional / Landmark Post Offices ---
        const curatedKey = o.name.replace(/\s+/g, " ").trim().toLowerCase();
        const curated = CURATED_LANDMARK_COORDS[curatedKey];
        if (curated) {
            resolved.set(o.id, {
                lat: Number(curated.lat.toFixed(6)),
                lon: Number(curated.lon.toFixed(6)),
                precision: "EXACT_POI",
                tier: "T0B_CURATED_LANDMARK",
                detail: curated.label,
            });
            return;
        }

        // --- Tier 1: Expanded OSM Post Offices (exact POI pin!) ---
        const osmCands: OsmPoCandidate[] = [];
        if (code) osmCands.push(...(osmByPostcode.get(code) || []));
        for (const v of variants.primary) {
            const ps = toSriLankanPhonetic(v);
            if (ps.length >= 3) osmCands.push(...(osmByStrict.get(ps) || []));
        }
        if (osmCands.length > 0) {
            const hit = pickBestCoord(osmCands, district, ctrlCoord, maxCtrlKm, (c) => {
                const nameMatch = variants.primary.some(
                    (v) => toSriLankanPhonetic(v) === c.pStrict
                );
                const codeMatch = Boolean(code && c.postcode === code);
                if (nameMatch && codeMatch) return -20;
                if (nameMatch) return -10;
                if (codeMatch) return -5;
                return 10;
            });
            if (hit) {
                resolved.set(o.id, {
                    lat: Number(hit.lat.toFixed(6)),
                    lon: Number(hit.lon.toFixed(6)),
                    precision: "EXACT_POI",
                    tier: "T1_OSM_PO_V2",
                    detail: hit.cand.name,
                });
                return;
            }
        }

        // --- Tier 2: srilanka-cities.sql (double-verified postcode + name + district!) ---
        if (district) {
            const cityCands: CitySqlCandidate[] = [];
            if (code) {
                for (const c of cityByPostcode.get(code) || []) {
                    if (c.district === district) cityCands.push(c);
                }
            }
            for (const v of variants.primary) {
                const ps = toSriLankanPhonetic(v);
                if (ps.length >= 3) {
                    cityCands.push(...(cityByDistStrict.get(`${district}|${ps}`) || []));
                }
            }
            if (cityCands.length > 0) {
                // Only trust postcode-only match if name also matches or shares a token/loose phonetic
                const matched = cityCands.filter((c) =>
                    variants.primary.some(
                        (v) =>
                            toSriLankanPhonetic(v) === c.pStrict ||
                            toSriLankanPhoneticLoose(toSriLankanPhonetic(v)) === c.pLoose
                    )
                );
                const hit = pickBestCoord(matched, district, ctrlCoord, maxCtrlKm, (c) =>
                    code && c.postcode === code ? -10 : 0
                );
                if (hit) {
                    resolved.set(o.id, {
                        lat: Number(hit.lat.toFixed(6)),
                        lon: Number(hit.lon.toFixed(6)),
                        precision: "VILLAGE_CENTROID",
                        tier: "T2_CITIES_SQL",
                        detail: `${hit.cand.name} (${hit.cand.postcode || "no-code"})`,
                    });
                    return;
                }
            }
        }

        // --- Tier 3a: Strict Phonetic Match in Canonical Sri Lanka Places (exact District) ---
        if (district) {
            const strictPlaces: BuiltPlaceRecord[] = [];
            for (const v of variants.primary) {
                const ps = toSriLankanPhonetic(v);
                if (ps.length >= 3) {
                    strictPlaces.push(...(placeByDistStrict.get(`${district}|${ps}`) || []));
                }
            }
            if (strictPlaces.length > 0) {
                const hit = pickBestCoord(strictPlaces, district, ctrlCoord, maxCtrlKm, placeTypeBonus);
                if (hit) {
                    resolved.set(o.id, {
                        lat: Number(hit.lat.toFixed(6)),
                        lon: Number(hit.lon.toFixed(6)),
                        precision: "VILLAGE_CENTROID",
                        tier: "T3A_PLACE_STRICT",
                        detail: `${hit.cand.name} (${hit.cand.placeType})`,
                    });
                    return;
                }
            }

            // --- Tier 3b: Loose Phonetic Match in exact District ---
            const loosePlaces: BuiltPlaceRecord[] = [];
            for (const v of variants.primary) {
                const pl = toSriLankanPhoneticLoose(toSriLankanPhonetic(v));
                if (pl.length >= 4) {
                    loosePlaces.push(...(placeByDistLoose.get(`${district}|${pl}`) || []));
                }
            }
            if (loosePlaces.length > 0) {
                const hit = pickBestCoord(loosePlaces, district, ctrlCoord, maxCtrlKm, placeTypeBonus);
                if (hit) {
                    resolved.set(o.id, {
                        lat: Number(hit.lat.toFixed(6)),
                        lon: Number(hit.lon.toFixed(6)),
                        precision: "VILLAGE_CENTROID",
                        tier: "T3B_PLACE_LOOSE",
                        detail: `${hit.cand.name} (${hit.cand.placeType})`,
                    });
                    return;
                }
            }

            // --- Tier 3c: Qualifier-Stripped Match in exact District ---
            const strippedPlaces: BuiltPlaceRecord[] = [];
            for (const v of variants.stripped) {
                const ps = toSriLankanPhonetic(v);
                if (ps.length >= 3) {
                    strippedPlaces.push(...(placeByDistStrict.get(`${district}|${ps}`) || []));
                    const pl = toSriLankanPhoneticLoose(ps);
                    if (pl.length >= 4) {
                        strippedPlaces.push(...(placeByDistLoose.get(`${district}|${pl}`) || []));
                    }
                }
            }
            if (strippedPlaces.length > 0) {
                const hit = pickBestCoord(strippedPlaces, district, ctrlCoord, maxCtrlKm, placeTypeBonus);
                if (hit) {
                    resolved.set(o.id, {
                        lat: Number(hit.lat.toFixed(6)),
                        lon: Number(hit.lon.toFixed(6)),
                        precision: "VILLAGE_CENTROID",
                        tier: "T3C_QUALIFIER_STRIP",
                        detail: `${hit.cand.name} (${hit.cand.placeType})`,
                    });
                    return;
                }
            }

            // --- Tier 3d: Compound Word / Substring Token Match inside exact District (runs BEFORE cross-border!) ---
            // Handles cases like "Kallar" (Batticaloa) -> "Periyakallar" / "Koddaikallar" without jumping to Trincomalee!
            const distPool = placesByDistrict.get(district) || [];
            {
                const compoundMatches: Array<{ place: BuiltPlaceRecord; rank: number }> = [];
                for (const v of variants.primary) {
                    const qStrict = toSriLankanPhonetic(v);
                    if (qStrict.length < 5) continue;
                    for (const p of distPool) {
                        if (
                            p.phoneticStrict.endsWith(qStrict) ||
                            p.phoneticStrict.startsWith(qStrict) ||
                            (qStrict.length >= 6 && p.phoneticStrict.includes(qStrict))
                        ) {
                            const km = ctrlCoord
                                ? haversineKm(p.latitude, p.longitude, ctrlCoord.lat, ctrlCoord.lon)
                                : null;
                            if (km !== null && km > 28) continue;
                            const extraLen = Math.abs(p.phoneticStrict.length - qStrict.length);
                            if (extraLen > 8) continue;
                            compoundMatches.push({
                                place: p,
                                rank: (km ?? 0) + extraLen * 0.8 + placeTypeBonus(p),
                            });
                        }
                    }
                }
                if (compoundMatches.length > 0) {
                    compoundMatches.sort((a, b) => a.rank - b.rank);
                    const best = compoundMatches[0];
                    resolved.set(o.id, {
                        lat: Number(best.place.latitude.toFixed(6)),
                        lon: Number(best.place.longitude.toFixed(6)),
                        precision: "VILLAGE_CENTROID",
                        tier: "T3D_COMPOUND_DISTRICT",
                        detail: `${best.place.name} (${best.place.placeType})`,
                    });
                    return;
                }
            }

            // --- Tier 3e: Neighbor District Border Office Match ---
            // Handles genuine Sri Lanka Post border offices administered by an adjacent Postal Division
            // (e.g. Thalaiyady & Chempaiyanpattu in Vadamaradchchi East Jaffna -> Kilinochchi Postal Division)
            {
                const neighborCands: BuiltPlaceRecord[] = [];
                for (const nb of NEIGHBOR_DISTRICTS[district] || []) {
                    for (const v of [...variants.primary, ...variants.stripped]) {
                        const ps = toSriLankanPhonetic(v);
                        if (ps.length >= 4) {
                            neighborCands.push(...(placeByDistStrict.get(`${nb}|${ps}`) || []));
                            const pl = toSriLankanPhoneticLoose(ps);
                            if (pl.length >= 5) {
                                neighborCands.push(...(placeByDistLoose.get(`${nb}|${pl}`) || []));
                            }
                        }
                    }
                }
                const borderFiltered = neighborCands.filter((c) => {
                    if (ctrlCoord) {
                        return haversineKm(c.latitude, c.longitude, ctrlCoord.lat, ctrlCoord.lon) <= 22;
                    }
                    // For Main POs without controlling anchor, accept only true border places within 18 km of District bbox
                    return distanceToDistrictBboxKm(c.latitude, c.longitude, district) <= 18;
                });
                if (borderFiltered.length > 0) {
                    const hit = pickBestCoord(
                        borderFiltered,
                        null,
                        ctrlCoord,
                        22,
                        (c) =>
                            placeTypeBonus(c) +
                            distanceToDistrictBboxKm(c.latitude, c.longitude, district) * 0.5
                    );
                    if (hit) {
                        resolved.set(o.id, {
                            lat: Number(hit.lat.toFixed(6)),
                            lon: Number(hit.lon.toFixed(6)),
                            precision: "VILLAGE_CENTROID",
                            tier: "T3E_BORDER_NEIGHBOR",
                            detail: `${hit.cand.name} (${hit.cand.district})`,
                        });
                        return;
                    }
                }
            }

            // --- Tier 4: Strict Bounded Damerau-Levenshtein Fuzzy Match in exact District ---
            // Guarded tightly: d <= 1 for len >= 6, d <= 2 ONLY for len >= 10 with matching 2-char prefix!
            const fuzzyMatches: Array<{ place: BuiltPlaceRecord; dist: number; kmToCtrl: number | null }> = [];
            for (const v of [...variants.primary, ...variants.stripped]) {
                const qStrict = toSriLankanPhonetic(v);
                const qLoose = toSriLankanPhoneticLoose(qStrict);
                if (qStrict.length < 6) continue;
                const maxEdit = qStrict.length >= 10 ? 2 : 1;

                for (const p of distPool) {
                    if (p.phoneticStrict.charCodeAt(0) !== qStrict.charCodeAt(0)) continue;
                    let editD = maxEdit + 1;
                    if (Math.abs(p.phoneticStrict.length - qStrict.length) <= maxEdit) {
                        const d1 = boundedDamerauLevenshtein(qStrict, p.phoneticStrict, maxEdit);
                        if (d1 <= maxEdit && d1 < editD) editD = d1;
                    }
                    if (editD > 1 && Math.abs(p.phoneticLoose.length - qLoose.length) <= 1) {
                        const d2 = boundedDamerauLevenshtein(qLoose, p.phoneticLoose, 1);
                        if (d2 <= 1 && d2 < editD) editD = d2;
                    }
                    // For d === 2, require matching first 2 phonetic chars to prevent unrelated word drift
                    if (editD === 2 && p.phoneticStrict.slice(0, 2) !== qStrict.slice(0, 2)) {
                        continue;
                    }
                    if (editD <= maxEdit) {
                        const kmToCtrl = ctrlCoord
                            ? haversineKm(p.latitude, p.longitude, ctrlCoord.lat, ctrlCoord.lon)
                            : null;
                        if (kmToCtrl !== null && kmToCtrl > 28) continue;
                        fuzzyMatches.push({ place: p, dist: editD, kmToCtrl });
                    }
                }
                if (fuzzyMatches.length > 0) break;
            }

            if (fuzzyMatches.length > 0) {
                fuzzyMatches.sort((a, b) => {
                    if (a.dist !== b.dist) return a.dist - b.dist;
                    const ka = a.kmToCtrl ?? placeTypeBonus(a.place);
                    const kb = b.kmToCtrl ?? placeTypeBonus(b.place);
                    return ka - kb;
                });
                const best = fuzzyMatches[0];
                resolved.set(o.id, {
                    lat: Number(best.place.latitude.toFixed(6)),
                    lon: Number(best.place.longitude.toFixed(6)),
                    precision: "VILLAGE_CENTROID",
                    tier: "T4_FUZZY_DISTRICT",
                    detail: `${best.place.name} (d=${best.dist})`,
                });
                return;
            }

            // --- Tier 4b: Neighbor District Bounded Fuzzy (d=1, within 20 km of Controlling PO or 15 km of border) ---
            {
                const nbFuzzy: Array<{ place: BuiltPlaceRecord; rank: number }> = [];
                for (const nb of NEIGHBOR_DISTRICTS[district] || []) {
                    const nbPool = placesByDistrict.get(nb) || [];
                    for (const v of variants.primary) {
                        const qStrict = toSriLankanPhonetic(v);
                        if (qStrict.length < 7) continue;
                        for (const p of nbPool) {
                            if (p.phoneticStrict.slice(0, 2) !== qStrict.slice(0, 2)) continue;
                            if (Math.abs(p.phoneticStrict.length - qStrict.length) > 1) continue;
                            const d1 = boundedDamerauLevenshtein(qStrict, p.phoneticStrict, 1);
                            if (d1 <= 1) {
                                const km = ctrlCoord
                                    ? haversineKm(p.latitude, p.longitude, ctrlCoord.lat, ctrlCoord.lon)
                                    : distanceToDistrictBboxKm(p.latitude, p.longitude, district);
                                if (km <= 18) {
                                    nbFuzzy.push({ place: p, rank: km + placeTypeBonus(p) });
                                }
                            }
                        }
                    }
                }
                if (nbFuzzy.length > 0) {
                    nbFuzzy.sort((a, b) => a.rank - b.rank);
                    const best = nbFuzzy[0];
                    resolved.set(o.id, {
                        lat: Number(best.place.latitude.toFixed(6)),
                        lon: Number(best.place.longitude.toFixed(6)),
                        precision: "VILLAGE_CENTROID",
                        tier: "T4B_FUZZY_BORDER",
                        detail: `${best.place.name} (${best.place.district})`,
                    });
                    return;
                }
            }
        }
    };

    // PASS A: Geocode all Main / Controlling Post Offices FIRST (no controlling anchor needed)
    const mainOffices = offices.filter((o) => isMainType(o) || !o.controllingOfficeId);
    for (const o of mainOffices) {
        geocodeOne(o, false);
    }

    // PASS B: Geocode all Sub Post Offices using their Controlling Main PO as spatial anchor!
    const subOffices = offices.filter((o) => !resolved.has(o.id));
    for (const o of subOffices) {
        geocodeOne(o, true);
    }

    // PASS C: Retry any remaining Sub POs whose Controlling PO was geocoded in Pass B,
    // or match without Controlling PO anchor ONLY if unambiguous unique match in District
    for (const o of offices) {
        if (resolved.has(o.id)) continue;
        geocodeOne(o, true);
    }

    // PASS D (Tier 5): Transparent APPROX_CONTROLLING fallback for the tiny remaining tail
    let approxControllingCount = 0;
    const stillUnresolved: Array<{ name: string; division: string; type: string; code: string }> = [];

    for (const o of offices) {
        if (resolved.has(o.id)) continue;
        const dist = normalizeDistrictName(getField(o, "Division"));
        const ctrlOffice = o.controllingOfficeId ? officeById.get(o.controllingOfficeId) : undefined;
        const ctrlDist = ctrlOffice ? normalizeDistrictName(getField(ctrlOffice, "Division")) : null;
        const ctrl =
            o.controllingOfficeId && isCompatibleDistrict(dist, ctrlDist)
                ? resolved.get(o.controllingOfficeId)
                : null;
        if (ctrl) {
            resolved.set(o.id, {
                lat: ctrl.lat,
                lon: ctrl.lon,
                precision: "APPROX_CONTROLLING",
                tier: "T5_APPROX_CONTROLLING",
                detail: "Inherited from Controlling Office (needs pin)",
            });
            approxControllingCount++;
        } else {
            stillUnresolved.push({
                name: o.name,
                division: getField(o, "Division"),
                type: getField(o, "Type"),
                code: normalizePostalCode(o.postalCode),
            });
        }
    }

    // Apply coordinates back onto office records and collect stats
    const tierCounts: Record<string, number> = {};
    const precisionCounts: Record<string, number> = {};
    let mainGeocoded = 0;
    let mainTotal = 0;
    let subGeocoded = 0;
    let subTotal = 0;
    let ctrlOutliers = 0;

    const updatedOffices = offices.map((o) => {
        const isMain = isMainType(o);
        if (isMain) mainTotal++;
        else subTotal++;

        const r = resolved.get(o.id);
        if (!r) return o;

        tierCounts[r.tier] = (tierCounts[r.tier] || 0) + 1;
        precisionCounts[r.precision] = (precisionCounts[r.precision] || 0) + 1;
        if (r.precision !== "APPROX_CONTROLLING") {
            if (isMain) mainGeocoded++;
            else subGeocoded++;
        }

        if (o.controllingOfficeId && r.precision !== "APPROX_CONTROLLING") {
            const c = resolved.get(o.controllingOfficeId);
            if (c && haversineKm(r.lat, r.lon, c.lat, c.lon) > 40) {
                ctrlOutliers++;
            }
        }

        return {
            ...o,
            latitude: r.lat,
            longitude: r.lon,
            coordPrecision: r.precision,
        };
    });

    // Save updated src/data/offices-enriched.json (and root post-office-enriched-2026-11-26.json if present)
    fs.writeFileSync(officesPath, JSON.stringify(updatedOffices), "utf8");
    const rootEnrichedPath = path.join(process.cwd(), "post-office-enriched-2026-11-26.json");
    if (fs.existsSync(rootEnrichedPath)) {
        fs.writeFileSync(rootEnrichedPath, JSON.stringify(updatedOffices, null, 2), "utf8");
    }

    // Audit Kilinochchi specifically (Karachchi's district!)
    const kilinochchiAudit = updatedOffices
        .filter((o) => getField(o, "Division") === "Kilinochchi")
        .map((o) => ({
            name: o.name,
            code: o.postalCode,
            type: getField(o, "Type"),
            lat: o.latitude,
            lon: o.longitude,
            precision: o.coordPrecision,
            tier: resolved.get(o.id)?.tier,
            detail: resolved.get(o.id)?.detail,
        }));

    const verifiedCount = updatedOffices.filter(
        (o) => o.latitude != null && o.longitude != null && o.coordPrecision !== "APPROX_CONTROLLING"
    ).length;

    const report = {
        generatedAt: new Date().toISOString(),
        totalOffices: offices.length,
        verifiedGeocoded: verifiedCount,
        verifiedCoveragePct: Number(((100 * verifiedCount) / offices.length).toFixed(2)),
        approxControllingFallback: approxControllingCount,
        completelyUnresolved: stillUnresolved.length,
        existingOsmRejectedOutOfDistrict: existingRejected,
        controllingDistanceOutliersOver40km: ctrlOutliers,
        mainOfficesVerified: `${mainGeocoded} / ${mainTotal} (${((100 * mainGeocoded) / mainTotal).toFixed(1)}%)`,
        subOfficesVerified: `${subGeocoded} / ${subTotal} (${((100 * subGeocoded) / subTotal).toFixed(1)}%)`,
        byTier: tierCounts,
        byPrecision: precisionCounts,
        sampleUnresolved: stillUnresolved.slice(0, 30),
        kilinochchiAudit,
    };

    fs.writeFileSync(
        path.join(process.cwd(), "scripts", "geocode-report.json"),
        JSON.stringify(report, null, 2),
        "utf8"
    );

    console.log("\n=== Phase 2 Geocode Summary ===");
    console.log(
        JSON.stringify(
            {
                ...report,
                kilinochchiAudit: `${kilinochchiAudit.filter((k) => k.precision !== "APPROX_CONTROLLING").length}/${kilinochchiAudit.length} verified in Kilinochchi`,
            },
            null,
            2
        )
    );
}

main();
