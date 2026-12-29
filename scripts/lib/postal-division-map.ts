/**
 * Canonical mapping between Sri Lanka's 30 Postal Divisions, 25 Administrative Districts,
 * 9 Provinces, and GeoNames ADM1/ADM2 codes.
 * Used across harvesting, place deduplication, and Post Office geocoding.
 */

export const CANONICAL_DISTRICTS = [
    "Colombo",
    "Gampaha",
    "Kalutara",
    "Kandy",
    "Matale",
    "Nuwara Eliya",
    "Galle",
    "Matara",
    "Hambantota",
    "Jaffna",
    "Kilinochchi",
    "Mannar",
    "Mullaitivu",
    "Vavuniya",
    "Batticaloa",
    "Ampara",
    "Trincomalee",
    "Kurunegala",
    "Puttalam",
    "Anuradhapura",
    "Polonnaruwa",
    "Badulla",
    "Monaragala",
    "Ratnapura",
    "Kegalle",
] as const;

export type CanonicalDistrict = (typeof CANONICAL_DISTRICTS)[number];

export const DISTRICT_TO_PROVINCE: Record<CanonicalDistrict, string> = {
    Colombo: "Western",
    Gampaha: "Western",
    Kalutara: "Western",
    Kandy: "Central",
    Matale: "Central",
    "Nuwara Eliya": "Central",
    Galle: "Southern",
    Matara: "Southern",
    Hambantota: "Southern",
    Jaffna: "Northern",
    Kilinochchi: "Northern",
    Mannar: "Northern",
    Mullaitivu: "Northern",
    Vavuniya: "Northern",
    Batticaloa: "Eastern",
    Ampara: "Eastern",
    Trincomalee: "Eastern",
    Kurunegala: "North Western",
    Puttalam: "North Western",
    Anuradhapura: "North Central",
    Polonnaruwa: "North Central",
    Badulla: "Uva",
    Monaragala: "Uva",
    Ratnapura: "Sabaragamuwa",
    Kegalle: "Sabaragamuwa",
};

/** Approximate bounding box [minLat, minLon, maxLat, maxLon] per district (with ~5km buffer). */
export const DISTRICT_BBOX: Record<CanonicalDistrict, [number, number, number, number]> = {
    Colombo: [6.72, 79.80, 7.05, 80.28],
    Gampaha: [6.91, 79.80, 7.36, 80.27],
    Kalutara: [6.36, 79.88, 6.84, 80.38],
    Kandy: [6.93, 80.38, 7.50, 81.04],
    Matale: [7.34, 80.42, 8.05, 81.05],
    "Nuwara Eliya": [6.72, 80.40, 7.22, 80.98],
    Galle: [5.95, 79.96, 6.48, 80.52],
    Matara: [5.88, 80.34, 6.42, 80.76],
    Hambantota: [5.98, 80.62, 6.55, 81.65],
    Jaffna: [9.45, 79.64, 9.88, 80.34],
    Kilinochchi: [9.14, 79.94, 9.72, 80.62],
    Mannar: [8.50, 79.65, 9.18, 80.45],
    Mullaitivu: [8.88, 80.18, 9.52, 80.98],
    Vavuniya: [8.56, 80.16, 9.08, 80.82],
    Batticaloa: [7.38, 81.20, 8.26, 81.88],
    Ampara: [6.48, 81.02, 7.80, 81.92],
    Trincomalee: [8.14, 80.75, 9.00, 81.55],
    Kurunegala: [7.22, 79.90, 8.24, 80.72],
    Puttalam: [7.22, 79.66, 8.58, 80.22],
    Anuradhapura: [7.78, 79.95, 8.95, 81.05],
    Polonnaruwa: [7.54, 80.68, 8.46, 81.46],
    Badulla: [6.62, 80.78, 7.56, 81.36],
    Monaragala: [6.22, 80.82, 7.58, 81.72],
    Ratnapura: [6.24, 80.14, 7.00, 80.98],
    Kegalle: [6.86, 80.14, 7.42, 80.58],
};

/** Maps Sri Lanka Post's 30 Postal Divisions to canonical Administrative Districts. */
export const POSTAL_DIVISION_TO_DISTRICT: Record<string, CanonicalDistrict> = {
    "colombo (north)": "Colombo",
    "colombo (south)": "Colombo",
    colombo: "Colombo",
    "gampaha (north)": "Gampaha",
    "gampaha (south)": "Gampaha",
    gampaha: "Gampaha",
    kaluthara: "Kalutara",
    kalutara: "Kalutara",
    "kandy (north)": "Kandy",
    "kandy (south)": "Kandy",
    kandy: "Kandy",
    matale: "Matale",
    nuwaraeliya: "Nuwara Eliya",
    "nuwara eliya": "Nuwara Eliya",
    "nuwara-eliya": "Nuwara Eliya",
    galle: "Galle",
    matara: "Matara",
    hambanthota: "Hambantota",
    hambantota: "Hambantota",
    jaffna: "Jaffna",
    kilinochchi: "Kilinochchi",
    killinochchi: "Kilinochchi",
    mannar: "Mannar",
    mullaitivu: "Mullaitivu",
    mullaittivu: "Mullaitivu",
    mullativu: "Mullaitivu",
    vavuniya: "Vavuniya",
    vavunia: "Vavuniya",
    batticaloa: "Batticaloa",
    ampara: "Ampara",
    amparai: "Ampara",
    akkaraipattu: "Ampara",
    trincomalee: "Trincomalee",
    "kurunegala (north)": "Kurunegala",
    "kurunegala (south)": "Kurunegala",
    kurunegala: "Kurunegala",
    puttalam: "Puttalam",
    puththalam: "Puttalam",
    anuradhapura: "Anuradhapura",
    polonnaruwa: "Polonnaruwa",
    badulla: "Badulla",
    monaragala: "Monaragala",
    moneragala: "Monaragala",
    rathnapura: "Ratnapura",
    ratnapura: "Ratnapura",
    kegalle: "Kegalle",
    kegalla: "Kegalle",
};

/** Neighboring districts (used ONLY for border-office fallback checks if a Postal Division straddles a district border). */
export const NEIGHBOR_DISTRICTS: Record<CanonicalDistrict, CanonicalDistrict[]> = {
    Colombo: ["Gampaha", "Kalutara", "Ratnapura", "Kegalle"],
    Gampaha: ["Colombo", "Puttalam", "Kurunegala", "Kegalle"],
    Kalutara: ["Colombo", "Ratnapura", "Galle"],
    Kandy: ["Matale", "Nuwara Eliya", "Kegalle", "Kurunegala", "Badulla", "Ampara"],
    Matale: ["Kandy", "Kurunegala", "Anuradhapura", "Polonnaruwa", "Ampara", "Badulla"],
    "Nuwara Eliya": ["Kandy", "Kegalle", "Ratnapura", "Badulla"],
    Galle: ["Kalutara", "Ratnapura", "Matara"],
    Matara: ["Galle", "Ratnapura", "Hambantota"],
    Hambantota: ["Matara", "Ratnapura", "Monaragala", "Ampara"],
    Jaffna: ["Kilinochchi"],
    Kilinochchi: ["Jaffna", "Mullaitivu", "Mannar"],
    Mannar: ["Kilinochchi", "Mullaitivu", "Vavuniya", "Anuradhapura", "Puttalam"],
    Mullaitivu: ["Kilinochchi", "Mannar", "Vavuniya", "Trincomalee"],
    Vavuniya: ["Mannar", "Mullaitivu", "Trincomalee", "Anuradhapura"],
    Batticaloa: ["Trincomalee", "Polonnaruwa", "Ampara"],
    Ampara: ["Batticaloa", "Polonnaruwa", "Matale", "Kandy", "Badulla", "Monaragala", "Hambantota"],
    Trincomalee: ["Mullaitivu", "Vavuniya", "Anuradhapura", "Polonnaruwa", "Batticaloa"],
    Kurunegala: ["Puttalam", "Anuradhapura", "Matale", "Kandy", "Kegalle", "Gampaha"],
    Puttalam: ["Mannar", "Anuradhapura", "Kurunegala", "Gampaha"],
    Anuradhapura: ["Mannar", "Vavuniya", "Trincomalee", "Polonnaruwa", "Matale", "Kurunegala", "Puttalam"],
    Polonnaruwa: ["Anuradhapura", "Trincomalee", "Batticaloa", "Ampara", "Matale"],
    Badulla: ["Matale", "Kandy", "Nuwara Eliya", "Ratnapura", "Monaragala", "Ampara"],
    Monaragala: ["Ampara", "Badulla", "Ratnapura", "Hambantota"],
    Ratnapura: ["Colombo", "Kalutara", "Galle", "Matara", "Hambantota", "Monaragala", "Badulla", "Nuwara Eliya", "Kegalle"],
    Kegalle: ["Gampaha", "Colombo", "Ratnapura", "Nuwara Eliya", "Kandy", "Kurunegala"],
};

export function normalizeDistrictName(raw?: string | null): CanonicalDistrict | null {
    if (!raw) return null;
    // Strip prefixes like "1: කොළඹ/ கொழும்பு/ Colombo"
    let cleaned = raw.trim();
    if (cleaned.includes("/")) {
        const parts = cleaned.split("/").map((s) => s.trim()).filter(Boolean);
        cleaned = parts[parts.length - 1] || cleaned;
    }
    cleaned = cleaned.replace(/^\d+\s*:\s*/, "").replace(/\s+district$/i, "").trim().toLowerCase();
    return POSTAL_DIVISION_TO_DISTRICT[cleaned] ?? null;
}

export function normalizeProvinceName(raw?: string | null, districtFallback?: CanonicalDistrict | null): string {
    if (districtFallback) return DISTRICT_TO_PROVINCE[districtFallback];
    if (!raw) return "";
    let cleaned = raw.trim();
    if (cleaned.includes("/")) {
        const parts = cleaned.split("/").map((s) => s.trim()).filter(Boolean);
        cleaned = parts[parts.length - 1] || cleaned;
    }
    cleaned = cleaned.replace(/^\d+\s*:\s*/, "").replace(/\s+province$/i, "").trim();
    const map: Record<string, string> = {
        western: "Western",
        central: "Central",
        southern: "Southern",
        northern: "Northern",
        eastern: "Eastern",
        "north western": "North Western",
        northwestern: "North Western",
        "north central": "North Central",
        northcentral: "North Central",
        uva: "Uva",
        sabaragamuwa: "Sabaragamuwa",
    };
    return map[cleaned.toLowerCase()] ?? cleaned;
}

export function isCoordInDistrictBbox(lat: number, lon: number, district: CanonicalDistrict): boolean {
    const [minLat, minLon, maxLat, maxLon] = DISTRICT_BBOX[district];
    return lat >= minLat && lat <= maxLat && lon >= minLon && lon <= maxLon;
}
