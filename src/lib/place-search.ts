/**
 * Unified Sri Lanka Village / GN Division / DS Division / Locality search & ranking engine.
 * Reuses the exact Sri Lankan phonetic, Indic script, and zero-allocation Damerau-Levenshtein
 * primitives from `office-search.ts` so villages and post offices share one consistent search feel.
 */

import {
    boundedDamerauLevenshtein,
    extractSearchTokens,
    toSriLankanPhonetic,
    toSriLankanPhoneticLoose,
} from "./office-search";
import { HAS_INDIC_SCRIPT_REGEX, normalizeScriptText } from "./place-aliases";
import type { NearestOfficeResult } from "./geo-nearest";

export type PlaceType =
    | "DS_DIVISION"
    | "TOWN"
    | "SUBURB"
    | "GN_DIVISION"
    | "VILLAGE"
    | "HAMLET"
    | "ESTATE";

export type PlaceCoordPrecision = "EXACT_POINT" | "GN_CENTROID" | "DS_CENTROID";

export interface SriLankaPlaceRecord {
    id?: string;
    slug: string;
    name: string;
    nameSi?: string | null;
    nameTa?: string | null;
    altNames?: string[];
    placeType: PlaceType;
    gnCode?: string | null;
    dsDivision: string;
    district: string;
    province: string;
    postalDivision?: string | null;
    latitude: number;
    longitude: number;
    coordPrecision: PlaceCoordPrecision;
    population?: number;
    indexable?: boolean;
    phoneticStrict: string;
    phoneticLoose: string;
    nearestOffices?: NearestOfficeResult[];
}

export interface SearchablePlaceMeta {
    slug: string;
    name: string;
    nameLower: string;
    nameCompact: string;
    nameSiNorm: string;
    nameTaNorm: string;
    altLower: string[];
    altStrict: string[];
    tokens: string[];
    tokensStrict: string[];
    phoneticStrict: string;
    phoneticLoose: string;
    dsLower: string;
    dsStrict: string;
    districtLower: string;
    districtStrict: string;
    placeType: PlaceType;
    typeRank: number;
    population: number;
    officialRank: number;
    coordRank: number;
}

export interface PreparedPlaceQuery {
    rawInput: string;
    cleaned: string;
    isIndic: boolean;
    indicNorm: string;
    qLower: string;
    qCompact: string;
    qStrict: string;
    qLoose: string;
    qTokens: string[];
    qTokensStrict: string[];
    qTokensLoose: string[];
}

export type PlaceMatchKind =
    | "exact"
    | "alias"
    | "phonetic"
    | "prefix"
    | "multi_token"
    | "contains"
    | "fuzzy";

export interface PlaceMatchScore {
    score: number;
    matchKind: PlaceMatchKind;
    isCorrection: boolean;
}

export interface RankedPlaceResult<T> {
    item: T;
    meta: SearchablePlaceMeta;
    score: number;
    matchKind: PlaceMatchKind;
    isCorrection: boolean;
}

const PLACE_TYPE_RANK: Record<PlaceType, number> = {
    DS_DIVISION: 0,
    TOWN: 1,
    SUBURB: 2,
    GN_DIVISION: 3,
    VILLAGE: 4,
    HAMLET: 5,
    ESTATE: 6,
};

const PLACE_NOISE_RE =
    /\b(nearest\s+post\s*office|post\s*office|postal\s*code|zip\s*code|postcode|divisional\s+secretariat|grama\s+niladhari|gn\s+division|ds\s+division|g\.?n\.?d\.?|d\.?s\.?d\.?|village|area|near|to)\b/gi;

export function cleanPlaceSearchTerm(raw: string): string {
    const trimmed = raw.trim();
    if (!trimmed) return "";
    if (HAS_INDIC_SCRIPT_REGEX.test(trimmed)) {
        return normalizeScriptText(trimmed);
    }
    const stripped = trimmed
        .replace(PLACE_NOISE_RE, " ")
        .replace(/\s+/g, " ")
        .trim();
    return stripped.length >= 2 ? stripped : trimmed;
}

export function buildSearchablePlaceMeta(place: {
    slug: string;
    name: string;
    nameSi?: string | null;
    nameTa?: string | null;
    altNames?: string[];
    placeType: PlaceType;
    gnCode?: string | null;
    dsDivision: string;
    district: string;
    coordPrecision: PlaceCoordPrecision;
    population?: number;
    phoneticStrict?: string;
    phoneticLoose?: string;
}): SearchablePlaceMeta {
    const nameTrimmed = place.name.trim();
    const nameLower = nameTrimmed.toLowerCase();
    const tokens = extractSearchTokens(nameTrimmed);
    const nameCompact = tokens.join("");
    const phoneticStrict = place.phoneticStrict || toSriLankanPhonetic(nameCompact);
    const phoneticLoose = place.phoneticLoose || toSriLankanPhoneticLoose(phoneticStrict);
    const tokensStrict = tokens.map(toSriLankanPhonetic).filter(Boolean);

    const altLower: string[] = [];
    const altStrict: string[] = [];
    if (place.altNames && place.altNames.length > 0) {
        for (const a of place.altNames) {
            const clean = a.trim().toLowerCase();
            if (!clean || clean === nameLower) continue;
            altLower.push(clean);
            const p = toSriLankanPhonetic(clean);
            if (p && p !== phoneticStrict && !altStrict.includes(p)) {
                altStrict.push(p);
            }
        }
    }

    const dsLower = (place.dsDivision || "").trim().toLowerCase();
    const districtLower = (place.district || "").trim().toLowerCase();

    return {
        slug: place.slug,
        name: nameTrimmed,
        nameLower,
        nameCompact,
        nameSiNorm: place.nameSi ? normalizeScriptText(place.nameSi) : "",
        nameTaNorm: place.nameTa ? normalizeScriptText(place.nameTa) : "",
        altLower,
        altStrict,
        tokens,
        tokensStrict,
        phoneticStrict,
        phoneticLoose,
        dsLower,
        dsStrict: toSriLankanPhonetic(dsLower),
        districtLower,
        districtStrict: toSriLankanPhonetic(districtLower),
        placeType: place.placeType,
        typeRank: PLACE_TYPE_RANK[place.placeType] ?? 5,
        population: place.population ?? 0,
        officialRank: place.gnCode || place.nameSi || place.nameTa ? 0 : 1,
        coordRank: place.coordPrecision === "EXACT_POINT" ? 0 : place.coordPrecision === "GN_CENTROID" ? 1 : 2,
    };
}

export function preparePlaceQuery(rawInput: string): PreparedPlaceQuery {
    const trimmed = rawInput.trim();
    const isIndic = HAS_INDIC_SCRIPT_REGEX.test(trimmed);
    const indicNorm = isIndic ? normalizeScriptText(trimmed) : "";
    const cleaned = cleanPlaceSearchTerm(trimmed);
    const qLower = cleaned.toLowerCase();
    const qTokens = extractSearchTokens(cleaned);
    const qCompact = qTokens.join("");
    const qStrict = toSriLankanPhonetic(qCompact);
    const qLoose = toSriLankanPhoneticLoose(qStrict);
    const qTokensStrict = qTokens.map(toSriLankanPhonetic).filter(Boolean);
    const qTokensLoose = qTokensStrict.map(toSriLankanPhoneticLoose).filter(Boolean);

    return {
        rawInput: trimmed,
        cleaned,
        isIndic,
        indicNorm,
        qLower,
        qCompact,
        qStrict,
        qLoose,
        qTokens,
        qTokensStrict,
        qTokensLoose,
    };
}

export function scorePlaceMatch(
    meta: SearchablePlaceMeta,
    pq: PreparedPlaceQuery
): PlaceMatchScore | null {
    // Indic script (Sinhala / Tamil) path
    if (pq.isIndic && pq.indicNorm) {
        const q = pq.indicNorm;
        if (meta.nameSiNorm === q || meta.nameTaNorm === q) {
            return { score: 1000, matchKind: "exact", isCorrection: false };
        }
        if (q.length >= 2) {
            if (
                (meta.nameSiNorm && meta.nameSiNorm.startsWith(q)) ||
                (meta.nameTaNorm && meta.nameTaNorm.startsWith(q))
            ) {
                return { score: 770, matchKind: "prefix", isCorrection: false };
            }
        }
        if (q.length >= 3) {
            if (
                (meta.nameSiNorm && meta.nameSiNorm.includes(q)) ||
                (meta.nameTaNorm && meta.nameTaNorm.includes(q))
            ) {
                return { score: 610, matchKind: "contains", isCorrection: false };
            }
        }
        return null;
    }

    const { qLower, qCompact, qStrict, qLoose } = pq;
    if (!qLower || /^\d+$/.test(qLower)) return null;

    // 1. Exact English name or compact name
    if (meta.nameLower === qLower || (qCompact.length >= 2 && meta.nameCompact === qCompact)) {
        return { score: 1000, matchKind: "exact", isCorrection: false };
    }

    // 2. Exact alternate name
    if (meta.altLower.includes(qLower)) {
        return { score: 940, matchKind: "alias", isCorrection: true };
    }

    // 3. Exact strict Sri Lankan phonetic match (e.g. "Karachi" -> "Karachchi", "Velamboda" -> "Welamboda")
    if (qStrict.length >= 3) {
        if (meta.phoneticStrict === qStrict) {
            return { score: 890, matchKind: "phonetic", isCorrection: true };
        }
        if (meta.altStrict.includes(qStrict)) {
            return { score: 870, matchKind: "alias", isCorrection: true };
        }
    }

    // 4. Exact loose Sri Lankan phonetic match (vowel a/e drift, prenasalization, Tamil ai <-> a like "Karaichchi" <-> "Karachchi")
    if (qLoose.length >= 4) {
        if (meta.phoneticLoose === qLoose) {
            return { score: 840, matchKind: "phonetic", isCorrection: true };
        }
        const qTamilLoose = qLoose.replace(/ai/g, "a");
        const mTamilLoose = meta.phoneticLoose.replace(/ai/g, "a");
        if (qTamilLoose.length >= 5 && qTamilLoose === mTamilLoose) {
            return { score: 825, matchKind: "phonetic", isCorrection: true };
        }
    }

    // 5. Multi-token match (e.g. "Medagama Kandy", "Karachchi Kilinochchi", "Pahala Bomiriya")
    if (pq.qTokens.length >= 2) {
        let nameHits = 0;
        let geoContextHits = 0;
        let allMatched = true;
        let usedCorrection = false;

        for (let i = 0; i < pq.qTokens.length; i++) {
            const qt = pq.qTokens[i];
            const qtStrict = pq.qTokensStrict[i] || qt;
            if (meta.tokens.some((t) => t === qt || (qt.length >= 3 && t.startsWith(qt)))) {
                nameHits++;
                continue;
            }
            if (
                qtStrict.length >= 3 &&
                meta.tokensStrict.some((t) => t === qtStrict || t.startsWith(qtStrict))
            ) {
                nameHits++;
                usedCorrection = true;
                continue;
            }
            if (
                (meta.districtLower && (meta.districtLower === qt || meta.districtLower.startsWith(qt))) ||
                (meta.dsLower && (meta.dsLower === qt || meta.dsLower.startsWith(qt))) ||
                (qtStrict.length >= 3 &&
                    (meta.districtStrict === qtStrict || meta.dsStrict === qtStrict))
            ) {
                geoContextHits++;
                continue;
            }
            // Allow single-edit typo on a token >= 4 chars
            if (qtStrict.length >= 4) {
                const maxD = qtStrict.length >= 7 ? 2 : 1;
                const fuzzyTok = meta.tokensStrict.some(
                    (t) =>
                        Math.abs(t.length - qtStrict.length) <= maxD &&
                        boundedDamerauLevenshtein(qtStrict, t, maxD) <= maxD
                );
                if (fuzzyTok) {
                    nameHits++;
                    usedCorrection = true;
                    continue;
                }
            }
            allMatched = false;
            break;
        }

        if (allMatched && nameHits > 0) {
            // Boost strongly when user explicitly disambiguated with district / DS division,
            // and give +25 when the matched name tokens cover 100% of the place's own name (e.g. "Medagama" > "Medagama Pallegama")
            const exactNameCoverage = nameHits === meta.tokens.length ? 25 : 0;
            const base = (geoContextHits > 0 ? 910 : 780) + exactNameCoverage;
            return {
                score: usedCorrection ? base - 30 : base,
                matchKind: "multi_token",
                isCorrection: usedCorrection,
            };
        }
    }

    // 6. Literal prefix match
    if (
        meta.nameLower.startsWith(qLower) ||
        (qCompact.length >= 3 && meta.nameCompact.startsWith(qCompact))
    ) {
        return { score: 750, matchKind: "prefix", isCorrection: false };
    }

    // 7. Strict phonetic prefix or exact token match
    if (qStrict.length >= 3) {
        if (meta.phoneticStrict.startsWith(qStrict)) {
            return { score: 700, matchKind: "phonetic", isCorrection: true };
        }
        if (meta.tokens.includes(qCompact) || meta.tokensStrict.includes(qStrict)) {
            return { score: 690, matchKind: "prefix", isCorrection: !meta.tokens.includes(qCompact) };
        }
    }

    // 8. Loose phonetic prefix
    if (qLoose.length >= 4 && meta.phoneticLoose.startsWith(qLoose)) {
        return { score: 640, matchKind: "phonetic", isCorrection: true };
    }

    // 9. Literal substring (min 4 chars to prevent noisy 2-3 char hits across 50k villages)
    if (qLower.length >= 4 && meta.nameLower.includes(qLower)) {
        return { score: 580, matchKind: "contains", isCorrection: false };
    }

    // 10. Bounded Damerau-Levenshtein fuzzy match on full phoneticStrict / phoneticLoose
    if (qStrict.length >= 4 && !/\d/.test(qStrict)) {
        const maxDist = qStrict.length >= 7 ? 2 : 1;
        let bestDist = maxDist + 1;
        let lenDiff = 99;

        if (Math.abs(meta.phoneticStrict.length - qStrict.length) <= maxDist) {
            const d = boundedDamerauLevenshtein(qStrict, meta.phoneticStrict, maxDist);
            if (d < bestDist) {
                bestDist = d;
                lenDiff = Math.abs(meta.phoneticStrict.length - qStrict.length);
            }
        }
        if (
            bestDist > 1 &&
            qLoose.length >= 5 &&
            Math.abs(meta.phoneticLoose.length - qLoose.length) <= maxDist
        ) {
            const dLoose = boundedDamerauLevenshtein(qLoose, meta.phoneticLoose, maxDist);
            if (dLoose < bestDist) {
                bestDist = dLoose;
                lenDiff = Math.abs(meta.phoneticLoose.length - qLoose.length) + 1;
            }
        }

        if (bestDist <= maxDist) {
            const sameStart =
                meta.phoneticStrict.charCodeAt(0) === qStrict.charCodeAt(0) ? 20 : 0;
            const score = 540 - (bestDist - 1) * 95 - Math.min(20, lenDiff * 3) + sameStart;
            return { score, matchKind: "fuzzy", isCorrection: true };
        }
    }

    return null;
}

export function compareRankedPlaces<T>(
    a: RankedPlaceResult<T>,
    b: RankedPlaceResult<T>,
    preferredDistrictLower?: string
): number {
    if (a.score !== b.score) return b.score - a.score;
    if (preferredDistrictLower) {
        const aPref = a.meta.districtLower === preferredDistrictLower ? 0 : 1;
        const bPref = b.meta.districtLower === preferredDistrictLower ? 0 : 1;
        if (aPref !== bPref) return aPref - bPref;
    }
    if (a.meta.typeRank !== b.meta.typeRank) return a.meta.typeRank - b.meta.typeRank;
    // Only let real major towns/cities (>= 5,000 pop) override official MOHA trilingual villages;
    // GeoNames often assigns synthetic placeholder pop=1000 to bare entries without GN/Sinhala/Tamil.
    const aMajorPop = a.meta.population >= 5000 ? a.meta.population : 0;
    const bMajorPop = b.meta.population >= 5000 ? b.meta.population : 0;
    if (aMajorPop !== bMajorPop) return bMajorPop - aMajorPop;
    if (a.meta.officialRank !== b.meta.officialRank) return a.meta.officialRank - b.meta.officialRank;
    if (a.meta.population !== b.meta.population) return b.meta.population - a.meta.population;
    if (a.meta.coordRank !== b.meta.coordRank) return a.meta.coordRank - b.meta.coordRank;
    if (a.meta.name.length !== b.meta.name.length) return a.meta.name.length - b.meta.name.length;
    const byName = a.meta.name.localeCompare(b.meta.name);
    if (byName !== 0) return byName;
    return a.meta.districtLower.localeCompare(b.meta.districtLower);
}

/**
 * Generates SQL-friendly spelling/phonetic search candidates for Postgres `pg_trgm` / ILIKE lookup.
 */
export function generatePlaceSqlVariants(rawQuery: string): string[] {
    const pq = preparePlaceQuery(rawQuery);
    if (pq.isIndic) {
        return pq.indicNorm ? [pq.indicNorm] : [];
    }
    const variants = new Set<string>();
    const add = (s: string) => {
        const clean = s.trim();
        if (clean.length >= 2) variants.add(clean);
    };
    add(pq.cleaned);
    add(pq.rawInput);
    // Common Sri Lankan Romanization swaps for prefix/trigram recall
    const lower = pq.cleaned.toLowerCase();
    if (/^v/.test(lower)) add("w" + lower.slice(1));
    if (/^w/.test(lower)) add("v" + lower.slice(1));
    if (/ch/.test(lower)) add(lower.replace(/ch/g, "chch"));
    if (/chch/.test(lower)) add(lower.replace(/chch/g, "ch"));
    if (/ai/.test(lower)) add(lower.replace(/ai/g, "a"));
    if (/th/.test(lower)) add(lower.replace(/th/g, "t"));
    if (/dh/.test(lower)) add(lower.replace(/dh/g, "d"));
    return Array.from(variants).slice(0, 6);
}
