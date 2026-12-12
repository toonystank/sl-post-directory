import type { LocalOfficeSearchEngine } from "@/lib/office-index";
import { lookupPrefixZone } from "@/lib/mail-routing";

/**
 * Common spelling variations used in SL Post tracking logs vs official directory office names.
 */
const TRACKING_OFFICE_ALIASES: Record<string, string> = {
    malambe: "Malabe",
    "mt lavinia": "Mount Lavinia",
    "mt. lavinia": "Mount Lavinia",
    "colombo gpo": "Colombo",
    "colombo cme": "Colombo",
    "central mail exchange": "Colombo",
    "lkcmba": "Colombo",
    "lkcmbb": "Colombo",
    "cmb": "Colombo",
    colombo: "Colombo",
    gpo: "Colombo",
    "kandy gpo": "Kandy",
    "galle gpo": "Galle",
    "jaffna gpo": "Jaffna",
    "nuwaraeliya": "Nuwara Eliya",
    "anuradhapura": "Anuradhapura",
    "kurunegala": "Kurunegala",
    "ratnapura": "Ratnapura",
    "badulla": "Badulla",
};

const LOCAL_IPS_OR_POSTCODE_REGEX = /^(?:[A-Z]{2,4})?(\d{5})$/i;

function extractValidSriLankaPostcode(candidate: string): string | null {
    const match = candidate.trim().match(LOCAL_IPS_OR_POSTCODE_REGEX);
    if (!match) return null;
    const code5 = match[1];
    return lookupPrefixZone(code5) ? code5 : null;
}

function buildPostcodeFallbackCandidates(code5: string): string[] {
    const candidates = [
        code5,
        `${code5.slice(0, 4)}0`, // e.g. 20001 -> 20000 (Kandy), 11501 -> 11500 (Negombo), 00101 -> 00100 (Colombo)
        `${code5.slice(0, 3)}00`, // e.g. 20015 -> 20000
        `${code5.slice(0, 2)}000`, // e.g. district HQ postcode (20000, 80000, 60000)
    ];
    if (code5.startsWith("00")) {
        candidates.push("00100");
    }
    return Array.from(new Set(candidates));
}

function resolveZoneBrowseQuery(code5: string): string {
    const zone = lookupPrefixZone(code5);
    if (!zone) return code5;
    if (zone.prefix === "00" || zone.prefix === "01" || zone.prefix === "10") {
        return "Colombo";
    }
    return zone.district;
}

export interface ResolvedTrackingOffice {
    displayName: string;
    slug?: string;
    postalCode?: string;
    division?: string;
    href: string;
}

/**
 * Resolve a raw tracking location or office query (e.g. "Malambe (CO)", "PO Badulla",
 * "Kandy (KY)", or Sri Lanka Local IPS codes like "KDP20001", "GLP80000", "20001")
 * to a rich Lanka Post Directory office entry (with direct `/office/[slug]` link and 5-digit postcode).
 */
export function resolveTrackingOffice(
    rawLabel: string,
    rawQuery: string | undefined,
    engine: LocalOfficeSearchEngine | null
): ResolvedTrackingOffice {
    const baseQuery = (rawQuery || rawLabel || "")
        .trim()
        .replace(/^PO\s+/i, "")
        .replace(/\s*\([A-Z]{2,4}\)\s*$/i, "")
        .replace(/\s+Post\s+Office$/i, "")
        .trim();

    if (!baseQuery) {
        return {
            displayName: rawLabel,
            href: "/browse",
        };
    }

    const normalizedAlias = TRACKING_OFFICE_ALIASES[baseQuery.toLowerCase()] || baseQuery;
    const postcodeCandidate = extractValidSriLankaPostcode(normalizedAlias);

    if (postcodeCandidate) {
        const zoneFallbackName = resolveZoneBrowseQuery(postcodeCandidate);

        if (engine) {
            // 1. Try exact 5-digit postcode, then progressively rounded controlling-office postcodes
            for (const candidateCode of buildPostcodeFallbackCandidates(postcodeCandidate)) {
                const matches = engine.autocompleteRich(candidateCode, "name", 5);
                const exactCodeMatch = matches.find(
                    (m) => m.postalCode === candidateCode && Boolean(m.slug)
                );
                if (exactCodeMatch?.slug) {
                    return {
                        displayName: rawLabel,
                        slug: exactCodeMatch.slug,
                        postalCode: exactCodeMatch.postalCode,
                        division: exactCodeMatch.division,
                        href: `/office/${exactCodeMatch.slug}`,
                    };
                }
            }

            // 2. Fallback to the postal zone's primary district office
            const zoneMatches = engine.autocompleteRich(zoneFallbackName, "name", 3);
            const bestZone =
                zoneMatches.find(
                    (m) => m.queryValue.toLowerCase() === zoneFallbackName.toLowerCase()
                ) || zoneMatches[0];
            if (bestZone?.slug) {
                return {
                    displayName: rawLabel,
                    slug: bestZone.slug,
                    postalCode: bestZone.postalCode,
                    division: bestZone.division,
                    href: `/office/${bestZone.slug}`,
                };
            }
        }

        return {
            displayName: rawLabel,
            href: `/browse?q=${encodeURIComponent(zoneFallbackName)}`,
        };
    }

    if (engine) {
        const matches = engine.autocompleteRich(normalizedAlias, "name", 3);
        const best =
            matches.find((m) => m.queryValue.toLowerCase() === normalizedAlias.toLowerCase()) ||
            matches.find((m) =>
                m.queryValue.toLowerCase().startsWith(normalizedAlias.toLowerCase())
            ) ||
            matches[0];

        if (best && best.slug) {
            return {
                displayName: rawLabel,
                slug: best.slug,
                postalCode: best.postalCode,
                division: best.division,
                href: `/office/${best.slug}`,
            };
        }
    }

    return {
        displayName: rawLabel,
        href: `/browse?q=${encodeURIComponent(normalizedAlias)}`,
    };
}

export interface FormattedTrackingTimestamp {
    raw: string;
    dateShort: string;
    timeShort: string;
    postmarkDate: string;
    postmarkTime?: string;
}

const MONTHS_SHORT = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"];
const MONTHS_UPPER = ["JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"];

function buildFormattedTimestamp(
    raw: string,
    year: number,
    monthIdx: number,
    day: number,
    hasTime: boolean,
    hour24: number,
    minute: number
): FormattedTrackingTimestamp {
    const monthShort = MONTHS_SHORT[monthIdx] || String(monthIdx + 1).padStart(2, "0");
    const monthUpper = MONTHS_UPPER[monthIdx] || String(monthIdx + 1).padStart(2, "0");
    const yy = String(year).slice(-2);

    const dateShort = `${day} ${monthShort} ${year}`;
    const postmarkDate = `${String(day).padStart(2, "0")} ${monthUpper} ${yy}`;

    if (!hasTime) {
        return {
            raw,
            dateShort,
            timeShort: "",
            postmarkDate,
        };
    }

    const period = hour24 >= 12 ? "PM" : "AM";
    const hour12 = hour24 % 12 === 0 ? 12 : hour24 % 12;
    const minPadded = String(minute).padStart(2, "0");

    return {
        raw,
        dateShort,
        timeShort: `${hour12}:${minPadded} ${period}`,
        postmarkDate,
        postmarkTime: `${period} ${String(hour12).padStart(2, "0")}.${minPadded}`,
    };
}

/**
 * Parse SL Post & UPU GTT timestamps such as:
 * - "2026-11-16 16:26:00" / ISO "2026-11-16T16:26:00Z"
 * - "12/10/2026 12:53 PM" (UPU Global Track & Trace en-US format)
 * - "16/11/2026 16:26"
 * into human-readable date/time and authentic circular date stamp (Postmark) strings.
 */
export function formatTrackingTimestamp(raw?: string): FormattedTrackingTimestamp | null {
    if (!raw || typeof raw !== "string") return null;
    const trimmed = raw.trim();
    if (!trimmed) return null;

    // 1. ISO / SL Post format: YYYY-MM-DD[T ]HH:mm(:ss)?
    const isoMatch = trimmed.match(/^(\d{4})-(\d{2})-(\d{2})(?:[T\s]+(\d{1,2}):(\d{2})(?::(\d{2}))?)?/);
    if (isoMatch) {
        const year = Number.parseInt(isoMatch[1], 10);
        const monthIdx = Number.parseInt(isoMatch[2], 10) - 1;
        const day = Number.parseInt(isoMatch[3], 10);
        const hasTime = isoMatch[4] !== undefined && isoMatch[5] !== undefined;
        const hour24 = hasTime ? Number.parseInt(isoMatch[4], 10) : 0;
        const minute = hasTime ? Number.parseInt(isoMatch[5], 10) : 0;
        return buildFormattedTimestamp(trimmed, year, monthIdx, day, hasTime, hour24, minute);
    }

    // 2. UPU Global Track & Trace format: M/D/YYYY h:mm(:ss)? (AM|PM)? or D/M/YYYY HH:mm
    const slashMatch = trimmed.match(
        /^(\d{1,2})\/(\d{1,2})\/(\d{4})(?:\s+(\d{1,2}):(\d{2})(?::(\d{2}))?\s*(AM|PM)?)?/i
    );
    if (slashMatch) {
        const p1 = Number.parseInt(slashMatch[1], 10);
        const p2 = Number.parseInt(slashMatch[2], 10);
        const year = Number.parseInt(slashMatch[3], 10);
        // UPU GTT uses en-US M/D/YYYY; only flip to D/M/YYYY when first component > 12
        const month = p1 > 12 && p2 <= 12 ? p2 : p1;
        const day = p1 > 12 && p2 <= 12 ? p1 : p2;
        const monthIdx = month - 1;

        const hasTime = slashMatch[4] !== undefined && slashMatch[5] !== undefined;
        let hour24 = hasTime ? Number.parseInt(slashMatch[4], 10) : 0;
        const minute = hasTime ? Number.parseInt(slashMatch[5], 10) : 0;
        const ampm = slashMatch[7]?.toUpperCase();
        if (hasTime && ampm) {
            if (ampm === "PM" && hour24 < 12) hour24 += 12;
            if (ampm === "AM" && hour24 === 12) hour24 = 0;
        }
        if (monthIdx >= 0 && monthIdx <= 11 && day >= 1 && day <= 31) {
            return buildFormattedTimestamp(trimmed, year, monthIdx, day, hasTime, hour24, minute);
        }
    }

    return {
        raw: trimmed,
        dateShort: trimmed,
        timeShort: "",
        postmarkDate: trimmed.slice(0, 9).toUpperCase(),
    };
}
