/**
 * Pure spatial distance & nearest Sri Lanka Post office selection engine.
 * Shared across build-time precomputation, server APIs (/api/offices/nearby, /api/places/*),
 * and client-side GPS "Near Me" sorting against the v5 compact office index.
 */

import { normalizePostalCode } from "./site";

export const SRI_LANKA_BOUNDS = {
    minLat: 5.85,
    maxLat: 9.92,
    minLon: 79.45,
    maxLon: 81.95,
} as const;

const EARTH_RADIUS_KM = 6371.0088;
const DEG_TO_RAD = Math.PI / 180;

export type CoordPrecision =
    | "ADMIN_VERIFIED"
    | "EXACT_POI"
    | "VILLAGE_CENTROID"
    | "APPROX_CONTROLLING";

export type NearestOfficeRole = "nearest" | "nearest_delivery" | "nearest_main";

export interface GeoOfficeCandidate {
    id: string;
    slug: string;
    name: string;
    postalCode: string;
    shortCode?: string;
    type?: string;
    grade?: string;
    division?: string;
    delivery?: string;
    phone?: string;
    rmsc?: string | null;
    operatingHours?: string | null;
    latitude: number | null | undefined;
    longitude: number | null | undefined;
    coordPrecision?: string | null;
    controllingOffice?: {
        id?: string;
        slug: string;
        name: string;
        postalCode?: string;
        shortCode?: string;
    } | null;
}

export interface NearestOfficeResult {
    officeId: string;
    slug: string;
    name: string;
    postalCode: string;
    shortCode?: string;
    type: string;
    division: string;
    delivery: string;
    phone?: string;
    rmsc?: string | null;
    operatingHours?: string | null;
    latitude: number;
    longitude: number;
    coordPrecision?: string;
    distanceKm: number;
    roles: NearestOfficeRole[];
    controllingOffice?: {
        slug: string;
        name: string;
        postalCode: string;
        shortCode?: string;
    } | null;
}

export function isValidSriLankaCoord(lat: unknown, lon: unknown): boolean {
    return (
        typeof lat === "number" &&
        typeof lon === "number" &&
        Number.isFinite(lat) &&
        Number.isFinite(lon) &&
        lat >= SRI_LANKA_BOUNDS.minLat &&
        lat <= SRI_LANKA_BOUNDS.maxLat &&
        lon >= SRI_LANKA_BOUNDS.minLon &&
        lon <= SRI_LANKA_BOUNDS.maxLon
    );
}

/**
 * Great-circle Haversine distance in kilometers between two WGS84 points.
 */
export function haversineKm(lat1: number, lon1: number, lat2: number, lon2: number): number {
    const dLat = (lat2 - lat1) * DEG_TO_RAD;
    const dLon = (lon2 - lon1) * DEG_TO_RAD;
    const rLat1 = lat1 * DEG_TO_RAD;
    const rLat2 = lat2 * DEG_TO_RAD;
    const sinHalfLat = Math.sin(dLat / 2);
    const sinHalfLon = Math.sin(dLon / 2);
    const a =
        sinHalfLat * sinHalfLat +
        Math.cos(rLat1) * Math.cos(rLat2) * sinHalfLon * sinHalfLon;
    return 2 * EARTH_RADIUS_KM * Math.atan2(Math.sqrt(a), Math.sqrt(Math.max(0, 1 - a)));
}

export function roundDistanceKm(km: number): number {
    if (!Number.isFinite(km) || km < 0) return 0;
    if (km < 10) return Number(km.toFixed(1));
    return Number(km.toFixed(1));
}

export function formatDistanceLabel(km: number, locale: string = "en"): string {
    if (!Number.isFinite(km) || km < 0) return "";
    if (km < 1) {
        const meters = Math.max(50, Math.round((km * 1000) / 50) * 50);
        if (locale === "si") return `මී. ${meters}`;
        if (locale === "ta") return `${meters} மீ`;
        return `${meters} m`;
    }
    const val = km < 10 ? km.toFixed(1) : Math.round(km).toString();
    if (locale === "si") return `කි.මී. ${val}`;
    if (locale === "ta") return `${val} கி.மீ`;
    return `${val} km`;
}

export function isMainPostOfficeType(type?: string | null, grade?: string | null): boolean {
    const t = (type || "").trim().toLowerCase();
    const g = (grade || "").trim().toLowerCase();
    if (g.includes("supra")) return true;
    return (
        t === "post office" ||
        t === "main post office" ||
        t === "supra post office" ||
        t === "general post office"
    );
}

export function isDeliveryOfficeWithCode(delivery?: string | null, postalCode?: string | null): boolean {
    const code = normalizePostalCode(postalCode);
    if (!/^\d{5}$/.test(code)) return false;
    const d = (delivery || "").trim().toLowerCase();
    return d === "yes" || d === "delivery";
}

function coordReliabilityRank(precision?: string | null): number {
    switch (precision) {
        case "ADMIN_VERIFIED":
        case "EXACT_POI":
            return 0;
        case "VILLAGE_CENTROID":
            return 1;
        case "APPROX_CONTROLLING":
            return 3;
        default:
            return 1;
    }
}

export interface SelectNearestOptions {
    limit?: number;
    deliveryOnly?: boolean;
    mainOnly?: boolean;
    /** Exclude low-confidence APPROX_CONTROLLING coordinates when genuine geocoded offices exist within 35 km */
    preferVerifiedCoords?: boolean;
}

/**
 * Finds the top `limit` nearest Sri Lanka Post offices for a WGS84 point.
 * Guarantees (when not restricted by `deliveryOnly`/`mainOnly`) that the returned
 * set surfaces:
 *  1. The overall nearest office (`roles` includes `"nearest"`)
 *  2. The nearest Delivery Post Office with a valid 5-digit postcode (`"nearest_delivery"`)
 *  3. The nearest Main Post Office (`"nearest_main"`)
 * so users searching rural villages always get BOTH the closest counter AND the right postal code.
 */
export function selectNearestOffices(
    lat: number,
    lon: number,
    candidates: readonly GeoOfficeCandidate[],
    options: SelectNearestOptions = {}
): NearestOfficeResult[] {
    const limit = Math.min(Math.max(options.limit ?? 5, 1), 25);
    const preferVerified = options.preferVerifiedCoords !== false;

    interface ScoredCandidate {
        cand: GeoOfficeCandidate;
        code: string;
        type: string;
        delivery: string;
        distanceKm: number;
        isDeliveryCoded: boolean;
        isMain: boolean;
        reliability: number;
    }

    const valid: ScoredCandidate[] = [];
    for (const cand of candidates) {
        const cLat = cand.latitude;
        const cLon = cand.longitude;
        if (typeof cLat !== "number" || typeof cLon !== "number" || !isValidSriLankaCoord(cLat, cLon)) continue;
        // Skip RMSC-only sorting hubs (not public counter offices)
        const type = (cand.type || "Post Office").trim();
        if (/rmsc|sorting\s*hub/i.test(type)) continue;

        const code = normalizePostalCode(cand.postalCode);
        const delivery = (cand.delivery || "").trim();
        const isDeliveryCoded = isDeliveryOfficeWithCode(delivery, code);
        const isMain = isMainPostOfficeType(type, cand.grade);

        if (options.deliveryOnly && !isDeliveryCoded) continue;
        if (options.mainOnly && !isMain) continue;

        const distanceKm = haversineKm(lat, lon, cLat, cLon);
        valid.push({
            cand,
            code,
            type,
            delivery,
            distanceKm,
            isDeliveryCoded,
            isMain,
            reliability: coordReliabilityRank(cand.coordPrecision),
        });
    }

    if (valid.length === 0) return [];

    // Filter out APPROX_CONTROLLING fallback pins when verified offices exist nearby
    let pool = valid;
    if (preferVerified) {
        const verifiedNearby = valid.filter((v) => v.reliability <= 1 && v.distanceKm <= 35);
        if (verifiedNearby.length >= Math.min(limit, 3)) {
            pool = valid.filter((v) => v.reliability <= 1);
        }
    }

    const compareCandidates = (a: ScoredCandidate, b: ScoredCandidate): number => {
        const diff = a.distanceKm - b.distanceKm;
        // Within 150 m, prefer verified POI, then Delivery coded PO, then Main PO
        if (Math.abs(diff) <= 0.15) {
            if (a.reliability !== b.reliability) return a.reliability - b.reliability;
            if (a.isDeliveryCoded !== b.isDeliveryCoded) return a.isDeliveryCoded ? -1 : 1;
            if (a.isMain !== b.isMain) return a.isMain ? -1 : 1;
        }
        return diff !== 0 ? diff : a.cand.name.localeCompare(b.cand.name);
    };

    pool.sort(compareCandidates);

    const overallNearest = pool[0];

    const closestDeliveryPo = pool.find((s) => s.isDeliveryCoded) ?? null;

    // Real Sri Lanka Post rule: when the #1 closest office is a local Non-Delivery / uncoded
    // Sub Post Office (e.g. Heeressagala 700 m or Dangolla 100 m) controlled by a nearby coded
    // Delivery Post Office (e.g. Kandy 20000 at 3.1 km), that Controlling Office handles street
    // delivery for the village's beat — NOT an unrelated SPO in another division (e.g. Uda Peradeniya 20404).
    // Guard against upstream far-away controlling links (> 12 km or > 2.5x a closer delivery PO).
    let controllingDelivery: ScoredCandidate | null = null;
    const ctrlRef = overallNearest.cand.controllingOffice;
    const ctrlCode = normalizePostalCode(ctrlRef?.postalCode);
    if (
        !options.deliveryOnly &&
        !options.mainOnly &&
        !overallNearest.isDeliveryCoded &&
        overallNearest.distanceKm <= 4.0 &&
        ctrlRef &&
        /^\d{5}$/.test(ctrlCode)
    ) {
        const match =
            pool.find(
                (s) =>
                    (ctrlRef.id && s.cand.id === ctrlRef.id) ||
                    (ctrlRef.slug && s.cand.slug === ctrlRef.slug)
            ) ?? null;
        const closeToSpo = overallNearest.distanceKm <= 1.2;
        const reasonableVsClosest =
            !closestDeliveryPo || match === null || match.distanceKm <= closestDeliveryPo.distanceKm * 2.5;
        if (match && match.distanceKm <= 12 && /^\d{5}$/.test(match.code) && (closeToSpo || reasonableVsClosest)) {
            controllingDelivery = match;
        }
    }

    const nearestDelivery = controllingDelivery ?? closestDeliveryPo;
    const nearestMain =
        (controllingDelivery?.isMain ? controllingDelivery : null) ??
        pool.find((s) => s.isMain && /^\d{5}$/.test(s.code)) ??
        pool.find((s) => s.isMain) ??
        null;

    const picked: ScoredCandidate[] = [];
    const seenIds = new Set<string>();

    const add = (entry: ScoredCandidate | null) => {
        if (!entry || seenIds.has(entry.cand.id)) return;
        seenIds.add(entry.cand.id);
        picked.push(entry);
    };

    // Start with closest slots, reserving room if needed for nearest delivery & nearest main PO
    const mustInclude: ScoredCandidate[] = [];
    if (nearestDelivery && !options.deliveryOnly) mustInclude.push(nearestDelivery);
    if (nearestMain && !options.mainOnly && nearestMain.distanceKm <= 60) mustInclude.push(nearestMain);

    for (const entry of pool) {
        if (picked.length >= limit) break;
        add(entry);
    }

    // Ensure nearestDelivery and nearestMain are represented in Top-N (swapping tail non-essential entries if needed)
    for (const essential of mustInclude) {
        if (seenIds.has(essential.cand.id)) continue;
        if (picked.length < limit) {
            add(essential);
        } else {
            // Replace the furthest non-essential entry
            for (let i = picked.length - 1; i >= 1; i--) {
                const existing = picked[i];
                const isProtected =
                    existing.cand.id === overallNearest.cand.id ||
                    existing.cand.id === nearestDelivery?.cand.id ||
                    existing.cand.id === nearestMain?.cand.id;
                if (!isProtected) {
                    seenIds.delete(existing.cand.id);
                    picked[i] = essential;
                    seenIds.add(essential.cand.id);
                    break;
                }
            }
        }
    }

    picked.sort(compareCandidates);

    return picked.map((entry) => {
        const roles: NearestOfficeRole[] = [];
        if (entry.cand.id === overallNearest.cand.id) roles.push("nearest");
        if (nearestDelivery && entry.cand.id === nearestDelivery.cand.id) roles.push("nearest_delivery");
        if (nearestMain && entry.cand.id === nearestMain.cand.id) roles.push("nearest_main");

        const ctrl = entry.cand.controllingOffice;
        return {
            officeId: entry.cand.id,
            slug: entry.cand.slug,
            name: entry.cand.name,
            postalCode: entry.code,
            ...(entry.cand.shortCode ? { shortCode: entry.cand.shortCode } : {}),
            type: entry.type,
            division: entry.cand.division || "",
            delivery: entry.delivery,
            ...(entry.cand.phone ? { phone: entry.cand.phone } : {}),
            ...(entry.cand.rmsc ? { rmsc: entry.cand.rmsc } : {}),
            ...(entry.cand.operatingHours ? { operatingHours: entry.cand.operatingHours } : {}),
            latitude: Number(entry.cand.latitude!.toFixed(5)),
            longitude: Number(entry.cand.longitude!.toFixed(5)),
            ...(entry.cand.coordPrecision ? { coordPrecision: entry.cand.coordPrecision } : {}),
            distanceKm: roundDistanceKm(entry.distanceKm),
            roles,
            ...(ctrl
                ? {
                      controllingOffice: {
                          slug: ctrl.slug,
                          name: ctrl.name,
                          postalCode: normalizePostalCode(ctrl.postalCode),
                          ...(ctrl.shortCode ? { shortCode: ctrl.shortCode } : {}),
                      },
                  }
                : {}),
        };
    });
}

export interface EffectivePostalCodeResult {
    office: NearestOfficeResult;
    postalCode: string;
    viaControllingOffice: {
        slug: string;
        name: string;
        postalCode: string;
        shortCode?: string;
    } | null;
}

/**
 * Resolves the single, non-contradictory recommended postal code for a village/place:
 * 1. If the #1 nearest office has its own 5-digit postcode, use it directly.
 * 2. If the #1 nearest office is a local counter-only SPO (<= 4 km) under a coded
 *    controlling office (e.g. Heeressagala -> Kandy 20000), use its controlling office's
 *    5-digit postcode instead of jumping to a different village's SPO.
 * 3. Otherwise fall back to the nearest coded delivery office.
 */
export function resolveEffectivePostalCode(
    nearestOffices: readonly NearestOfficeResult[]
): EffectivePostalCodeResult | null {
    if (!nearestOffices || nearestOffices.length === 0) return null;
    const top = nearestOffices[0];
    const topCode = normalizePostalCode(top.postalCode);
    if (/^\d{5}$/.test(topCode)) {
        return { office: top, postalCode: topCode, viaControllingOffice: null };
    }
    const delivery =
        nearestOffices.find(
            (o) => o.roles.includes("nearest_delivery") && /^\d{5}$/.test(normalizePostalCode(o.postalCode))
        ) ?? nearestOffices.find((o) => /^\d{5}$/.test(normalizePostalCode(o.postalCode)));
    const ctrl = top.controllingOffice;
    const ctrlCode = normalizePostalCode(ctrl?.postalCode);
    // Trust #1 SPO's controlling office when it matches the validated nearest_delivery office
    // (guarantees zero contradiction with selectNearestOffices' distance guard!)
    if (
        ctrl &&
        /^\d{5}$/.test(ctrlCode) &&
        (!delivery || delivery.slug === ctrl.slug || normalizePostalCode(delivery.postalCode) === ctrlCode)
    ) {
        return {
            office: top,
            postalCode: ctrlCode,
            viaControllingOffice: {
                slug: ctrl.slug,
                name: ctrl.name,
                postalCode: ctrlCode,
                ...(ctrl.shortCode ? { shortCode: ctrl.shortCode } : {}),
            },
        };
    }
    if (delivery) {
        return {
            office: delivery,
            postalCode: normalizePostalCode(delivery.postalCode),
            viaControllingOffice: null,
        };
    }
    if (ctrl && /^\d{5}$/.test(ctrlCode)) {
        return {
            office: top,
            postalCode: ctrlCode,
            viaControllingOffice: {
                slug: ctrl.slug,
                name: ctrl.name,
                postalCode: ctrlCode,
                ...(ctrl.shortCode ? { shortCode: ctrl.shortCode } : {}),
            },
        };
    }
    return null;
}

export function buildGoogleMapsDirectionsUrl(
    destLat: number,
    destLon: number,
    originLat?: number | null,
    originLon?: number | null
): string {
    const params = new URLSearchParams({
        api: "1",
        destination: `${destLat.toFixed(6)},${destLon.toFixed(6)}`,
    });
    if (
        typeof originLat === "number" &&
        typeof originLon === "number" &&
        Number.isFinite(originLat) &&
        Number.isFinite(originLon)
    ) {
        params.set("origin", `${originLat.toFixed(6)},${originLon.toFixed(6)}`);
    }
    return `https://www.google.com/maps/dir/?${params.toString()}`;
}
