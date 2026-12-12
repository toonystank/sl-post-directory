import * as cheerio from "cheerio";
import { lookupPrefixZone } from "@/lib/mail-routing";
import type {
    CodTrackingResult,
    SlpTrackingEvent,
    SlpTrackingResult,
    TrackingStatusCategory,
    TrackingStep,
    UpuTrackingEvent,
    UpuTrackingResult,
} from "./types";
import {
    buildCodSteps,
    classifyCodStatus,
    estimateCodDelivery,
} from "./status";

export { buildCodSteps, classifyCodStatus, estimateCodDelivery };

const COD_KEY_LABELS: Record<string, string> = {
    acceptingpo: "Accepting Post Office",
    dateaccepted: "Date Accepted",
    deliverypo: "Delivery Post Office",
    receiveddate: "Received Date",
    posettled: "Settled Post Office",
    settleddate: "Settled Date",
};

/**
 * Clean a Post Office name from SL Post responses for display:
 * "PO Badulla" -> "Badulla Post Office"
 */
export function formatOfficeDisplayName(raw: string): string {
    const trimmed = raw.trim();
    if (!trimmed) return "";
    if (/^PO\s+/i.test(trimmed)) {
        return `${trimmed.replace(/^PO\s+/i, "").trim()} Post Office`;
    }
    return trimmed.replace(/\bPO\b/g, "Post Office").trim();
}

/**
 * Extract a clean search term to link a Post Office location to Lanka Post Directory.
 * Examples:
 * - "PO Badulla" -> "Badulla"
 * - "Malambe (CO)" -> "Malambe"
 * - "Kandy (KY)" -> "Kandy"
 */
export function extractOfficeSearchQuery(raw: string): string | undefined {
    const cleaned = raw
        .trim()
        .replace(/^PO\s+/i, "")
        .replace(/\s*\([A-Z]{2,4}\)\s*$/i, "")
        .replace(/\s+Post\s+Office$/i, "")
        .trim();
    return cleaned.length >= 2 ? cleaned : undefined;
}

export interface ParsedCodSummaryRow {
    barcode: string;
    found: boolean;
    statusText: string;
    detailsCsrfToken?: string;
    errorMessage?: string;
}

export interface ParsedCodSummaryPage {
    csrfToken: string;
    rows: ParsedCodSummaryRow[];
    rateLimited: boolean;
}

/**
 * Extract hidden csrf_token from any bepost.lk/p/Search page.
 */
export function extractBepostCsrfToken(html: string): string {
    const $ = cheerio.load(html);
    const val = $('input[name="csrf_token"]').first().attr("value");
    return val ? val.trim() : "";
}

/**
 * Parse the HTML returned by POST https://bepost.lk/p/Search/New_serch_barcode.php
 */
export function parseCodSummaryHtml(html: string): ParsedCodSummaryPage {
    const $ = cheerio.load(html);
    const bodyLower = $("body").text().toLowerCase();
    const rateLimited = bodyLower.includes("please wait a moment");
    const csrfToken = extractBepostCsrfToken(html);

    const rows: ParsedCodSummaryRow[] = [];

    $("table.result-table tr").each((i, row) => {
        if (i === 0) return; // header
        const cells = $(row).find("td");
        if (cells.length === 0) return;

        const barcode = $(cells[0]).text().trim().toUpperCase();
        if (!barcode) return;

        if (cells.length === 2 || $(cells[1]).attr("colspan")) {
            const msg = $(cells[1]).text().trim();
            rows.push({
                barcode,
                found: false,
                statusText: "Not Found",
                errorMessage: msg || "No record found",
            });
            return;
        }

        const statusText = $(cells[1]).text().trim();
        const detailsCsrf = $(cells[2]).find('input[name="csrf_token"]').attr("value")?.trim();

        rows.push({
            barcode,
            found: true,
            statusText: statusText || "Pending",
            detailsCsrfToken: detailsCsrf || csrfToken,
        });
    });

    return { csrfToken, rows, rateLimited };
}


/**
 * Parse the detail table from either:
 * - POST https://bepost.lk/p/Search/New_serch_barcode.php (with details_barcode)
 * - POST https://bepost.lk/p/Search/ (single search)
 */
export function parseCodDetailsHtml(html: string, requestedBarcode: string): CodTrackingResult | null {
    const $ = cheerio.load(html);
    const bodyLower = $("body").text().toLowerCase();

    if (
        bodyLower.includes("no record found") ||
        bodyLower.includes("invalid barcode") ||
        bodyLower.includes("please wait a moment")
    ) {
        return null;
    }

    const kv = new Map<string, { rawKey: string; value: string }>();

    $("table.result-table tr, table tr").each((_, row) => {
        const cols = $(row).find("td");
        if (cols.length >= 2) {
            const rawKey = $(cols[0]).text().trim();
            const value = $(cols[1]).text().trim();
            if (rawKey) {
                kv.set(rawKey.toLowerCase(), { rawKey, value });
            }
        }
    });

    if (kv.size === 0 || (!kv.has("status") && !kv.has("barcode"))) {
        return null;
    }

    const barcode = (kv.get("barcode")?.value || requestedBarcode).toUpperCase();
    const statusLabel = kv.get("status")?.value || "Pending";

    const rawAccepting = kv.get("acceptingpo")?.value || "";
    const dateAccepted = kv.get("dateaccepted")?.value || undefined;
    const rawDelivery = kv.get("deliverypo")?.value || "";
    const receivedDate = kv.get("receiveddate")?.value || undefined;
    const rawSettled = kv.get("posettled")?.value || "";
    const settledDate = kv.get("settleddate")?.value || undefined;

    const acceptingOffice = rawAccepting ? formatOfficeDisplayName(rawAccepting) : undefined;
    const deliveryOffice = rawDelivery ? formatOfficeDisplayName(rawDelivery) : undefined;
    const settledOffice = rawSettled ? formatOfficeDisplayName(rawSettled) : undefined;

    const statusCategory = classifyCodStatus(statusLabel, Boolean(receivedDate));

    const knownKeys = new Set([
        "barcode",
        "status",
        "acceptingpo",
        "dateaccepted",
        "deliverypo",
        "receiveddate",
        "posettled",
        "settleddate",
    ]);

    const extraFields: Array<{ key: string; label: string; value: string }> = [];
    for (const [lowerKey, entry] of kv.entries()) {
        if (!knownKeys.has(lowerKey) && entry.value) {
            const label =
                COD_KEY_LABELS[lowerKey] ??
                entry.rawKey.replace(/([a-z])([A-Z])/g, "$1 $2").replace(/\bPO\b/g, "Post Office");
            extraFields.push({
                key: lowerKey,
                label,
                value: formatOfficeDisplayName(entry.value),
            });
        }
    }

    return {
        service: "cod",
        barcode,
        statusLabel,
        statusCategory,
        acceptingOffice,
        acceptingOfficeQuery: rawAccepting ? extractOfficeSearchQuery(rawAccepting) : undefined,
        dateAccepted,
        deliveryOffice,
        deliveryOfficeQuery: rawDelivery ? extractOfficeSearchQuery(rawDelivery) : undefined,
        receivedDate,
        settledOffice,
        settledOfficeQuery: rawSettled ? extractOfficeSearchQuery(rawSettled) : undefined,
        settledDate,
        extraFields: extraFields.length > 0 ? extraFields : undefined,
        deliveryEstimate: estimateCodDelivery(statusCategory, acceptingOffice, deliveryOffice),
        steps: buildCodSteps(statusCategory, acceptingOffice, deliveryOffice, settledOffice),
        checkedAt: new Date().toISOString(),
    };
}

export interface ParsedSlpResponse {
    status: "ok" | "invalid_captcha" | "not_found";
    result?: SlpTrackingResult;
}

function deriveSlpStatus(latestEventText: string): {
    label: string;
    category: TrackingStatusCategory;
    stepIndex: number;
} {
    const ev = latestEventText.toLowerCase();

    if (ev.includes("return")) {
        return { label: "Returned", category: "returned", stepIndex: 4 };
    }
    if (
        (ev.includes("deliver") &&
            (ev.includes("item delivered") ||
                ev.includes("successful") ||
                ev.includes("delivered to") ||
                ev === "delivered"))
    ) {
        return { label: "Delivered", category: "delivered", stepIndex: 4 };
    }
    if (ev.includes("handed over to post man") || ev.includes("handed over to postman") || ev.includes("out for delivery")) {
        return { label: "Out for Delivery", category: "out_for_delivery", stepIndex: 3 };
    }
    if (ev.includes("receive") && ev.includes("delivery office")) {
        return { label: "Arrived at Delivery Office", category: "arrived", stepIndex: 2 };
    }
    if ((ev.includes("send") || ev.includes("dispatch")) && ev.includes("delivery")) {
        return { label: "In Transit to Delivery Office", category: "in_transit", stepIndex: 1 };
    }
    if (ev.includes("receive") && ev.includes("customer")) {
        return { label: "Accepted", category: "accepted", stepIndex: 0 };
    }

    return {
        label: latestEventText || "In Transit",
        category: "in_transit",
        stepIndex: 1,
    };
}

/**
 * Parse HTML returned by POST https://slpmail.slpost.gov.lk/track/index.php
 */
export function parseSlpHtml(html: string, requestedBarcode: string): ParsedSlpResponse {
    const $ = cheerio.load(html);
    const bodyText = $("body").text();
    const bodyLower = bodyText.toLowerCase();

    // Check explicit invalid CAPTCHA errors first
    if (
        bodyLower.includes("invalid code") ||
        bodyLower.includes("incorrect verification") ||
        bodyLower.includes("validation code does not match") ||
        bodyLower.includes("captcha") && bodyLower.includes("not match")
    ) {
        return { status: "invalid_captcha" };
    }

    if (
        bodyLower.includes("no record found") ||
        bodyLower.includes("no tracking information is available") ||
        bodyLower.includes("not found")
    ) {
        return { status: "not_found" };
    }

    const events: SlpTrackingEvent[] = [];

    $("table tr").each((_, row) => {
        // Ignore form layout rows
        if ($(row).find("input, select, button, form, img, textarea").length > 0) return;

        const cols = $(row).find("td");
        if (cols.length < 5) return;

        const idText = $(cols[0]).text().trim();
        if (!/^\d+$/.test(idText)) return; // Skip header row ("ID") or decorative rows

        const identNo = $(cols[1]).text().trim().toUpperCase() || requestedBarcode.toUpperCase();
        const eventText = $(cols[2]).text().trim();
        const dateTime = $(cols[3]).text().trim();
        const location = $(cols[4]).text().trim();

        if (!eventText && !dateTime) return;

        events.push({
            id: Number.parseInt(idText, 10),
            barcode: identNo,
            event: eventText,
            dateTime,
            location,
            officeQuery: extractOfficeSearchQuery(location),
        });
    });

    if (events.length === 0) {
        // If the page returned the form again without tracking rows, it's almost always a CAPTCHA mismatch
        if ($('input[name="input"]').length > 0 || bodyLower.includes("validation code")) {
            return { status: "invalid_captcha" };
        }
        return { status: "not_found" };
    }

    // Sort by numeric ID ascending (chronological)
    events.sort((a, b) => a.id - b.id);

    const latest = events[events.length - 1];
    const derived = deriveSlpStatus(latest.event);

    let acceptingOffice: string | undefined;
    let dateAccepted: string | undefined;
    let deliveryOffice: string | undefined;
    let receivedDate: string | undefined;
    let deliveredDate: string | undefined;

    for (const ev of events) {
        const lower = ev.event.toLowerCase();
        if (lower.includes("receive") && lower.includes("customer")) {
            acceptingOffice = ev.location;
            dateAccepted = ev.dateTime;
        } else if (lower.includes("receive") && lower.includes("delivery office")) {
            deliveryOffice = ev.location;
            receivedDate = ev.dateTime;
        } else if (lower.includes("item delivered") || (lower.includes("deliver") && lower.includes("success"))) {
            deliveredDate = ev.dateTime;
            if (!deliveryOffice) deliveryOffice = ev.location;
        }
    }

    const firstLoc = events[0]?.location;
    const lastLoc = latest.location;
    const isReturned = derived.category === "returned";

    const stepLabels = [
        "Accepted",
        "In Transit",
        "Arrived",
        "Out for Delivery",
        isReturned ? "Returned" : "Delivered",
    ];
    const stepDetails = [
        firstLoc ? `Accepted at ${firstLoc}` : undefined,
        firstLoc ? `Dispatched from ${firstLoc}` : undefined,
        deliveryOffice || lastLoc ? `Arrived at ${deliveryOffice || lastLoc}` : undefined,
        lastLoc ? `With postman at ${lastLoc}` : undefined,
        isReturned
            ? lastLoc
                ? `Returned from ${lastLoc}`
                : "Returned"
            : lastLoc
                ? `Delivered at ${lastLoc}`
                : "Delivered",
    ];

    const steps: TrackingStep[] = stepLabels.map((label, idx) => {
        let state: TrackingStep["state"] = "upcoming";
        if (idx < derived.stepIndex) {
            state = "completed";
        } else if (idx === derived.stepIndex) {
            state = isReturned && idx === 4 ? "error" : idx === 4 ? "completed" : "active";
        }
        return { label, detail: stepDetails[idx], state };
    });

    let deliveryEstimate: string | undefined;
    if (derived.category === "out_for_delivery") {
        deliveryEstimate = "Out with postman — delivery expected today";
    } else if (derived.category === "arrived") {
        deliveryEstimate = "Delivery expected today or next working day";
    } else if (derived.category === "accepted" || derived.category === "in_transit") {
        deliveryEstimate = "Estimated delivery in 1–3 business days";
    }

    return {
        status: "ok",
        result: {
            service: "slp",
            barcode: latest.barcode || requestedBarcode.toUpperCase(),
            statusLabel: derived.label,
            statusCategory: derived.category,
            acceptingOffice,
            acceptingOfficeQuery: acceptingOffice ? extractOfficeSearchQuery(acceptingOffice) : undefined,
            dateAccepted,
            deliveryOffice: deliveryOffice || (derived.stepIndex >= 2 ? lastLoc : undefined),
            deliveryOfficeQuery:
                deliveryOffice || (derived.stepIndex >= 2 ? lastLoc : undefined)
                    ? extractOfficeSearchQuery(deliveryOffice || lastLoc)
                    : undefined,
            receivedDate,
            deliveredDate,
            deliveryEstimate,
            events,
            steps,
            checkedAt: new Date().toISOString(),
        },
    };
}

export interface UpuExtractedFormState {
    captchaImage: string;
    viewState: string;
    viewStateGenerator: string;
    eventValidation: string;
    captchaEncCode: string;
}

export interface ParsedUpuResponse {
    status: "ok" | "invalid_captcha" | "not_found";
    result?: UpuTrackingResult;
    warningMessage?: string;
    nextFormState?: UpuExtractedFormState | null;
}

const UPU_ACRONYMS = new Set(["USA", "UK", "UAE", "USSR", "DRC", "CAR", "SAR"]);

function formatUpuCountryName(raw?: string): string | undefined {
    const trimmed = raw?.trim();
    if (!trimmed) return undefined;
    const upper = trimmed.toUpperCase();
    if (UPU_ACRONYMS.has(upper)) return upper;
    // Title-case ALL-CAPS country names like "SRI LANKA" -> "Sri Lanka", "UNITED KINGDOM" -> "United Kingdom"
    if (trimmed === upper && trimmed.length > 2) {
        return trimmed
            .toLowerCase()
            .replace(/\b([a-z])/g, (m) => m.toUpperCase())
            .replace(/\b(Of|And|The)\b/g, (m) => m.toLowerCase());
    }
    return trimmed;
}

function parseUpuDateMs(raw?: string): number | null {
    if (!raw) return null;
    const trimmed = raw.trim();
    const iso = trimmed.match(/^(\d{4})-(\d{2})-(\d{2})(?:[T\s]+(\d{1,2}):(\d{2})(?::(\d{2}))?)?/);
    if (iso) {
        const dt = Date.UTC(
            Number.parseInt(iso[1], 10),
            Number.parseInt(iso[2], 10) - 1,
            Number.parseInt(iso[3], 10),
            iso[4] ? Number.parseInt(iso[4], 10) : 0,
            iso[5] ? Number.parseInt(iso[5], 10) : 0,
            iso[6] ? Number.parseInt(iso[6], 10) : 0
        );
        return Number.isFinite(dt) ? dt : null;
    }

    const slash = trimmed.match(
        /^(\d{1,2})\/(\d{1,2})\/(\d{4})(?:\s+(\d{1,2}):(\d{2})(?::(\d{2}))?\s*(AM|PM)?)?/i
    );
    if (slash) {
        const p1 = Number.parseInt(slash[1], 10);
        const p2 = Number.parseInt(slash[2], 10);
        const year = Number.parseInt(slash[3], 10);
        const month = p1 > 12 && p2 <= 12 ? p2 : p1;
        const day = p1 > 12 && p2 <= 12 ? p1 : p2;
        let hour = slash[4] ? Number.parseInt(slash[4], 10) : 0;
        const min = slash[5] ? Number.parseInt(slash[5], 10) : 0;
        const sec = slash[6] ? Number.parseInt(slash[6], 10) : 0;
        const ampm = slash[7]?.toUpperCase();
        if (ampm === "PM" && hour < 12) hour += 12;
        if (ampm === "AM" && hour === 12) hour = 0;
        const dt = Date.UTC(year, month - 1, day, hour, min, sec);
        return Number.isFinite(dt) ? dt : null;
    }

    const parsed = Date.parse(trimmed);
    return Number.isFinite(parsed) ? parsed : null;
}

const KNOWN_SL_UPU_LOCATION_ALIASES: Record<string, string> = {
    colombo: "Colombo",
    "colombo cme": "Colombo",
    "central mail exchange": "Colombo",
    lkcmba: "Colombo",
    lkcmbb: "Colombo",
    cmb: "Colombo",
    kandy: "Kandy",
    galle: "Galle",
    jaffna: "Jaffna",
    negombo: "Negombo",
    katunayake: "Katunayake",
    kurunegala: "Kurunegala",
    matara: "Matara",
    badulla: "Badulla",
    anuradhapura: "Anuradhapura",
    ratnapura: "Ratnapura",
    batticaloa: "Batticaloa",
    trincomalee: "Trincomalee",
    kalutara: "Kalutara",
    gampaha: "Gampaha",
    kegalle: "Kegalle",
    matale: "Matale",
    "nuwara eliya": "Nuwara Eliya",
    ampara: "Ampara",
    hambantota: "Hambantota",
    puttalam: "Puttalam",
    polonnaruwa: "Polonnaruwa",
    monaragala: "Monaragala",
    vavuniya: "Vavuniya",
    mannar: "Mannar",
    kilinochchi: "Kilinochchi",
    mullaitivu: "Mullaitivu",
    chilaw: "Chilaw",
    moratuwa: "Moratuwa",
    dehiwala: "Dehiwala",
    nugegoda: "Nugegoda",
    maharagama: "Maharagama",
    malabe: "Malabe",
    malambe: "Malabe",
    panadura: "Panadura",
};

/**
 * Matches Sri Lanka Post Local IPS counter/branch codes such as KDP20001, CMP00101, GLP80000
 * (2–4 uppercase letters followed by a 5-digit Sri Lanka postal zone/branch number).
 */
export const SL_LOCAL_IPS_CODE_REGEX = /^[A-Z]{2,4}(\d{5})$/i;

/**
 * Extract the 5-digit Sri Lanka postal zone/branch number from a Local IPS code
 * (e.g. "KDP20001" -> "20001"), validating that its 2-digit prefix is a real Sri Lanka postal zone.
 */
export function extractSriLankaLocalIpsPostalCode(raw: string): string | null {
    const trimmed = raw.trim();
    const match = trimmed.match(SL_LOCAL_IPS_CODE_REGEX);
    if (!match) return null;
    const code5 = match[1];
    return lookupPrefixZone(code5) ? code5 : null;
}

function resolveSriLankaUpuOfficeQuery(
    location: string | undefined,
    country: string | undefined,
    originCountry: string | undefined,
    destinationCountry: string | undefined,
    isOutwardOrOriginLeg: boolean,
    isInwardOrDestLeg: boolean
): string | undefined {
    const raw = location?.trim();
    if (!raw) return undefined;

    const lower = raw.toLowerCase();
    if (KNOWN_SL_UPU_LOCATION_ALIASES[lower]) {
        return KNOWN_SL_UPU_LOCATION_ALIASES[lower];
    }

    const isExplicitSl =
        (country && /sri\s*lanka|^lk$/i.test(country.trim())) ||
        (isOutwardOrOriginLeg && originCountry && /sri\s*lanka|^lk$/i.test(originCountry.trim())) ||
        (isInwardOrDestLeg && destinationCountry && /sri\s*lanka|^lk$/i.test(destinationCountry.trim()));

    if (!isExplicitSl) return undefined;

    // Smart fallback for Sri Lanka Post Local IPS counter/branch codes (e.g. KDP20001, GLP80000, NGP11501)
    const ipsPostalCode = extractSriLankaLocalIpsPostalCode(raw);
    if (ipsPostalCode) {
        return ipsPostalCode;
    }

    // Avoid falsely linking other opaque alphanumeric internal/exchange codes
    if (/^[A-Z]{2,4}\d{4,}$/i.test(raw)) {
        return undefined;
    }

    return extractOfficeSearchQuery(raw);
}

/**
 * Extract the CAPTCHA data-URI image and ASP.NET WebForms state fields
 * from https://globaltracktrace.ptc.post/gtt.web/Search.aspx
 */
export function extractUpuFormState(html: string): UpuExtractedFormState | null {
    if (!html || typeof html !== "string") return null;
    const $ = cheerio.load(html);

    const viewState = $('input[name="__VIEWSTATE"]').first().attr("value")?.trim() || "";
    const viewStateGenerator =
        $('input[name="__VIEWSTATEGENERATOR"]').first().attr("value")?.trim() || "";
    const eventValidation =
        $('input[name="__EVENTVALIDATION"]').first().attr("value")?.trim() || "";
    const captchaEncCode =
        $('input[name="txtCaptchaEncCode"]').first().attr("value")?.trim() || "";

    const rawImgSrc = $("#imgCaptcha").first().attr("src")?.trim() || "";
    const match = rawImgSrc.match(/^data:(image\/(?:jpeg|jpg|png|gif|webp));base64,([\s\S]+)$/i);
    if (!match) {
        return null;
    }
    const mime = match[1].toLowerCase() === "image/jpg" ? "image/jpeg" : match[1].toLowerCase();
    const b64 = match[2].replace(/\s+/g, "");
    if (b64.length < 40 || b64.length > 350_000 || !/^[A-Za-z0-9+/=]+$/.test(b64)) {
        return null;
    }

    if (!viewState || !eventValidation || !captchaEncCode) {
        return null;
    }

    return {
        captchaImage: `data:${mime};base64,${b64}`,
        viewState,
        viewStateGenerator,
        eventValidation,
        captchaEncCode,
    };
}

function deriveUpuStatus(
    summaryStatus: string | undefined,
    events: UpuTrackingEvent[]
): {
    label: string;
    category: TrackingStatusCategory;
    stepIndex: number;
} {
    const latest = events.length > 0 ? events[events.length - 1] : undefined;
    const combinedText = `${summaryStatus || ""} ${latest?.activity || ""} ${latest?.remarks || ""}`
        .trim()
        .toLowerCase();
    const latestLower = `${latest?.activity || ""} ${latest?.remarks || ""}`.trim().toLowerCase();
    const summaryLower = (summaryStatus || "").trim().toLowerCase();
    const allActivitiesLower = events.map((e) => e.activity.toLowerCase()).join(" | ");

    // 1. Returned / Undeliverable / Refused
    if (
        summaryLower.includes("return") ||
        latestLower.includes("return item to sender") ||
        latestLower.includes("returned to sender") ||
        latestLower.includes("return to sender") ||
        latestLower.includes("undeliverable")
    ) {
        return {
            label: summaryStatus?.trim() || "Returned to Sender",
            category: "returned",
            stepIndex: 4,
        };
    }

    // 2. Final Delivery (carefully exclude "unsuccessful delivery", "attempted delivery",
    //    "out for delivery", "delivery office", "pending delivery", "not delivered", "undelivered")
    const isNegativeDelivery =
        latestLower.includes("unsuccessful") ||
        latestLower.includes("attempt") ||
        latestLower.includes("failed") ||
        latestLower.includes("undelivered") ||
        latestLower.includes("not delivered") ||
        latestLower.includes("out for delivery") ||
        latestLower.includes("delivery office") ||
        latestLower.includes("pending delivery") ||
        summaryLower.includes("unsuccessful") ||
        summaryLower.includes("undelivered") ||
        summaryLower.includes("pending");

    if (
        !isNegativeDelivery &&
        (/\bdelivered\b/.test(summaryLower) ||
            summaryLower.includes("final delivery") ||
            /\bdelivered\b/.test(latestLower) ||
            latestLower.includes("final delivery") ||
            latestLower.includes("deliver item (inb)") ||
            latestLower.includes("delivery to recipient") ||
            latestLower === "delivery")
    ) {
        return {
            label: summaryStatus?.trim() || "Delivered",
            category: "delivered",
            stepIndex: 4,
        };
    }

    // 3. Out for delivery / Ready for collection / Delivery office / Attempted delivery
    if (
        latestLower.includes("out for delivery") ||
        latestLower.includes("handed over to postman") ||
        latestLower.includes("handed over to post man") ||
        latestLower.includes("delivery attempt") ||
        latestLower.includes("unsuccessful delivery") ||
        latestLower.includes("attempted delivery")
    ) {
        return {
            label: summaryStatus?.trim() || "Out for Delivery",
            category: "out_for_delivery",
            stepIndex: 3,
        };
    }

    if (
        latestLower.includes("delivery office") ||
        latestLower.includes("ready for collection") ||
        latestLower.includes("available for pickup") ||
        latestLower.includes("held at post office") ||
        latestLower.includes("awaiting collection")
    ) {
        return {
            label: summaryStatus?.trim() || "At Delivery Office",
            category: "arrived",
            stepIndex: 3,
        };
    }

    // 4. Arrived in destination country / Inward Office of Exchange / Customs
    const hasInwardOrCustoms =
        allActivitiesLower.includes("inward office of exchange") ||
        allActivitiesLower.includes("customs") ||
        allActivitiesLower.includes("import") ||
        allActivitiesLower.includes("destination country") ||
        latestLower.includes("receive item at office of exchange (inb)");

    if (hasInwardOrCustoms) {
        return {
            label: summaryStatus?.trim() || latest?.activity || "In Destination Country",
            category: "in_transit",
            stepIndex: 2,
        };
    }

    // 5. Dispatched / Outward Office of Exchange / Inserted into bag / On route
    const hasOutwardDispatch =
        allActivitiesLower.includes("outward office of exchange") ||
        allActivitiesLower.includes("departure") ||
        allActivitiesLower.includes("insert item into bag") ||
        allActivitiesLower.includes("dispatch") ||
        allActivitiesLower.includes("export") ||
        combinedText.includes("on route") ||
        combinedText.includes("en route") ||
        combinedText.includes("in transit");

    if (hasOutwardDispatch) {
        return {
            label: summaryStatus?.trim() || "On Route",
            category: "in_transit",
            stepIndex: 1,
        };
    }

    // 6. Posting / Collection / Accepted
    return {
        label: summaryStatus?.trim() || latest?.activity || "Posted",
        category: "accepted",
        stepIndex: 0,
    };
}

/**
 * Parse HTML returned by POST https://globaltracktrace.ptc.post/gtt.web/Search.aspx
 *
 * Handles:
 * - Invalid CAPTCHA (`#lblCaptchaInvalid`)
 * - Item summary table (`Tracking number | Origin | Destination | Status [| Estimated delivery]`)
 * - Activity summary table (`Local date/time | Activity | Location | Remarks` or
 *   `Local Date | Country | Location | Event | Extra Information`)
 * - Partial warning notices (e.g. `.warning`: "No tracking information is available from UNITED KINGDOM")
 * - Full not-found responses
 */
export function parseUpuHtml(html: string, requestedBarcode: string): ParsedUpuResponse {
    const nextFormState = extractUpuFormState(html);
    const $ = cheerio.load(html);

    const captchaInvalidText = $("#lblCaptchaInvalid").text().trim();
    if (captchaInvalidText) {
        return { status: "invalid_captcha", nextFormState };
    }

    const panel = $("#updatePanelMain").length > 0 ? $("#updatePanelMain") : $("body");

    // Collect visible .warning / .error notices (excluding ASP.NET "*" validators)
    const notices: string[] = [];
    const seenNotices = new Set<string>();
    panel.find(".warning, .error, span[id*='lblError'], span[id*='lblWarning'], span[id*='lblMessage'], span[id*='lblNoItem']").each((_, el) => {
        const $el = $(el);
        const style = ($el.attr("style") || "").toLowerCase().replace(/\s+/g, "");
        if (style.includes("visibility:hidden") || style.includes("display:none")) return;
        const text = $el.text().replace(/\s+/g, " ").trim();
        if (!text || text === "*" || text.toLowerCase() === "invalid captcha") return;
        if (!seenNotices.has(text)) {
            seenNotices.add(text);
            notices.push(text);
        }
    });

    if (notices.some((n) => /invalid\s+captcha|incorrect\s+captcha|captcha\s+is\s+not\s+valid/i.test(n))) {
        return { status: "invalid_captcha", nextFormState };
    }

    let summaryFound = false;
    let parsedBarcode = requestedBarcode.trim().toUpperCase();
    let originCountry: string | undefined;
    let destinationCountry: string | undefined;
    let summaryStatus: string | undefined;
    let mailClass: string | undefined;
    let estimatedDelivery: string | undefined;
    const extraFields: Array<{ key: string; label: string; value: string }> = [];

    const rawEvents: Array<{
        dateTime: string;
        activity: string;
        location?: string;
        country?: string;
        remarks?: string;
    }> = [];

    panel.find("table").each((_, tableEl) => {
        const $table = $(tableEl);
        // Ignore form / wrapper tables
        if ($table.find("input, select, textarea, form, iframe").length > 0) return;

        const rows = $table.find("tr").toArray();
        if (rows.length < 2) return;

        const firstRowCells = $(rows[0])
            .find("th, td")
            .toArray()
            .map((cell) => $(cell).text().replace(/\s+/g, " ").trim());
        const headersLower = firstRowCells.map((h) => h.toLowerCase());

        if (firstRowCells.length === 0) return;

        // 1. Detect "Item summary" table: Tracking number | Origin | Destination | Status [| Estimated delivery]
        const trackingIdx = headersLower.findIndex(
            (h) => h.includes("tracking") || h === "item" || h === "item id" || h === "barcode"
        );
        const originIdx = headersLower.findIndex((h) => h.includes("origin"));
        const destIdx = headersLower.findIndex((h) => h.includes("destination"));
        const statusIdx = headersLower.findIndex((h) => h === "status" || h.includes("item status"));

        if (trackingIdx !== -1 && (originIdx !== -1 || destIdx !== -1 || statusIdx !== -1)) {
            const estIdx = headersLower.findIndex((h) => h.includes("estimated") || h.includes("delivery"));
            const classIdx = headersLower.findIndex((h) => h.includes("class") || h.includes("product") || h.includes("service"));

            for (let r = 1; r < rows.length; r++) {
                const cells = $(rows[r])
                    .find("td")
                    .toArray()
                    .map((c) => $(c).text().replace(/\s+/g, " ").trim());
                if (cells.length === 0 || cells.every((c) => !c)) continue;

                summaryFound = true;
                if (cells[trackingIdx]) {
                    parsedBarcode = cells[trackingIdx].toUpperCase();
                }
                if (originIdx !== -1 && cells[originIdx]) {
                    originCountry = formatUpuCountryName(cells[originIdx]);
                }
                if (destIdx !== -1 && cells[destIdx]) {
                    destinationCountry = formatUpuCountryName(cells[destIdx]);
                }
                if (statusIdx !== -1 && cells[statusIdx]) {
                    summaryStatus = cells[statusIdx];
                }
                if (estIdx !== -1 && estIdx !== statusIdx && cells[estIdx]) {
                    estimatedDelivery = cells[estIdx];
                }
                if (classIdx !== -1 && cells[classIdx]) {
                    mailClass = cells[classIdx];
                }

                // Capture any additional non-empty summary columns
                const knownCols = new Set([trackingIdx, originIdx, destIdx, statusIdx, estIdx, classIdx]);
                for (let c = 0; c < cells.length; c++) {
                    if (!knownCols.has(c) && cells[c] && firstRowCells[c]) {
                        extraFields.push({
                            key: firstRowCells[c].toLowerCase().replace(/[^a-z0-9]+/g, "_"),
                            label: firstRowCells[c],
                            value: cells[c],
                        });
                    }
                }
                break;
            }
            return;
        }

        // 2. Detect "Activity summary" / Events table
        const dateIdx = headersLower.findIndex(
            (h) => h.includes("date") || h.includes("time") || h.includes("local") || h.includes("gmt")
        );
        const activityIdx = headersLower.findIndex(
            (h) =>
                h.includes("activity") ||
                h.includes("event") ||
                h.includes("description") ||
                h.includes("milestone") ||
                h === "status"
        );
        const locationIdx = headersLower.findIndex(
            (h) =>
                h.includes("location") ||
                h.includes("office") ||
                h.includes("facility") ||
                h.includes("city") ||
                h.includes("place")
        );
        const countryIdx = headersLower.findIndex((h) => h.includes("country"));
        const remarksIdx = headersLower.findIndex(
            (h) =>
                h.includes("remark") ||
                h.includes("extra") ||
                h.includes("detail") ||
                h.includes("reason") ||
                h.includes("note") ||
                h.includes("info")
        );

        if (dateIdx !== -1 && activityIdx !== -1) {
            for (let r = 1; r < rows.length; r++) {
                const cells = $(rows[r])
                    .find("td")
                    .toArray()
                    .map((c) => $(c).text().replace(/\s+/g, " ").trim());
                if (cells.length === 0 || cells.every((c) => !c)) continue;

                const dateTime = cells[dateIdx] || "";
                const activity = cells[activityIdx] || "";
                if (!dateTime && !activity) continue;

                rawEvents.push({
                    dateTime,
                    activity: activity || "Status Update",
                    location: locationIdx !== -1 && cells[locationIdx] ? cells[locationIdx] : undefined,
                    country:
                        countryIdx !== -1 && cells[countryIdx]
                            ? formatUpuCountryName(cells[countryIdx])
                            : undefined,
                    remarks: remarksIdx !== -1 && cells[remarksIdx] ? cells[remarksIdx] : undefined,
                });
            }
            return;
        }

        // 3. Fallback: 2-column key-value summary table
        if (firstRowCells.length === 2 && !summaryFound) {
            const kvRows = rows
                .map((row) =>
                    $(row)
                        .find("th, td")
                        .toArray()
                        .map((c) => $(c).text().replace(/\s+/g, " ").trim())
                )
                .filter((pair) => pair.length === 2 && pair[0] && pair[1]);

            for (const [k, v] of kvRows) {
                const kl = k.toLowerCase();
                if (kl.includes("origin")) {
                    originCountry = formatUpuCountryName(v);
                    summaryFound = true;
                } else if (kl.includes("destination")) {
                    destinationCountry = formatUpuCountryName(v);
                    summaryFound = true;
                } else if (kl === "status") {
                    summaryStatus = v;
                    summaryFound = true;
                } else if (kl.includes("class") || kl.includes("product")) {
                    mailClass = v;
                } else if (kl.includes("estimated")) {
                    estimatedDelivery = v;
                }
            }
        }
    });

    if (rawEvents.length === 0 && !summaryFound) {
        const panelLower = panel.text().toLowerCase();
        if (
            panelLower.includes("invalid captcha") ||
            panelLower.includes("incorrect captcha")
        ) {
            return { status: "invalid_captcha", nextFormState };
        }
        return {
            status: "not_found",
            warningMessage: notices[0],
            nextFormState,
        };
    }

    // Ensure chronological order (oldest -> newest)
    if (rawEvents.length >= 2) {
        const firstMs = parseUpuDateMs(rawEvents[0].dateTime);
        const lastMs = parseUpuDateMs(rawEvents[rawEvents.length - 1].dateTime);
        if (firstMs !== null && lastMs !== null && firstMs > lastMs) {
            rawEvents.reverse();
        }
    }

    let crossedIntoDestination = false;
    const events: UpuTrackingEvent[] = rawEvents.map((ev, idx) => {
        const lowerAct = ev.activity.toLowerCase();
        if (
            lowerAct.includes("inward office of exchange") ||
            lowerAct.includes("destination country") ||
            lowerAct.includes("(inb)")
        ) {
            crossedIntoDestination = true;
        }
        const isOutwardLeg = !crossedIntoDestination;
        const isInwardLeg = crossedIntoDestination;

        const officeQuery = resolveSriLankaUpuOfficeQuery(
            ev.location,
            ev.country,
            originCountry,
            destinationCountry,
            isOutwardLeg,
            isInwardLeg
        );

        return {
            id: idx + 1,
            dateTime: ev.dateTime,
            activity: ev.activity,
            location: ev.location,
            country: ev.country,
            remarks: ev.remarks,
            officeQuery,
        };
    });

    // Infer origin / destination country from event countries if summary table omitted them
    if (!originCountry) {
        originCountry = events.find((e) => e.country)?.country;
    }
    if (!destinationCountry) {
        const lastWithCountry = [...events].reverse().find((e) => e.country);
        if (lastWithCountry?.country && lastWithCountry.country !== originCountry) {
            destinationCountry = lastWithCountry.country;
        }
    }

    const derived = deriveUpuStatus(summaryStatus, events);
    const firstEvent = events[0];
    const latestEvent = events[events.length - 1];

    const acceptingOffice = firstEvent?.location || originCountry;
    const acceptingOfficeQuery = firstEvent?.officeQuery;
    const dateAccepted = firstEvent?.dateTime;

    let deliveryOffice: string | undefined;
    let deliveryOfficeQuery: string | undefined;
    let receivedDate: string | undefined;
    let deliveredDate: string | undefined;

    for (const ev of events) {
        const lower = ev.activity.toLowerCase();
        if (
            lower.includes("inward office of exchange") ||
            lower.includes("delivery office")
        ) {
            receivedDate = ev.dateTime;
            if (ev.location) {
                deliveryOffice = ev.location;
                deliveryOfficeQuery = ev.officeQuery;
            }
        }
        if (
            /\bdelivered\b/.test(lower) &&
            !lower.includes("undelivered") &&
            !lower.includes("not delivered") &&
            !lower.includes("unsuccessful")
        ) {
            deliveredDate = ev.dateTime;
            if (ev.location) {
                deliveryOffice = ev.location;
                deliveryOfficeQuery = ev.officeQuery;
            }
        }
    }

    if (!deliveryOffice && destinationCountry) {
        deliveryOffice = destinationCountry;
    }

    const isReturned = derived.category === "returned";
    const stepLabels = [
        "Posted",
        "Exported",
        "Destination",
        "Local Delivery",
        isReturned ? "Returned" : "Delivered",
    ];
    const stepDetails = [
        originCountry
            ? `Accepted in ${originCountry}`
            : acceptingOffice
              ? `Accepted at ${acceptingOffice}`
              : undefined,
        originCountry
            ? `Dispatched from ${originCountry}`
            : "Dispatched from outward exchange",
        destinationCountry
            ? `Arrived in ${destinationCountry}`
            : "Arrived at destination country",
        deliveryOffice
            ? `Delivery handling at ${deliveryOffice}`
            : "Out for local delivery",
        isReturned
            ? "Returned to sender"
            : destinationCountry
              ? `Delivered in ${destinationCountry}`
              : "Delivered",
    ];

    const steps: TrackingStep[] = stepLabels.map((label, idx) => {
        let state: TrackingStep["state"] = "upcoming";
        if (idx < derived.stepIndex) {
            state = "completed";
        } else if (idx === derived.stepIndex) {
            state = isReturned && idx === 4 ? "error" : idx === 4 ? "completed" : "active";
        }
        return { label, detail: stepDetails[idx], state };
    });

    let deliveryEstimate = estimatedDelivery;
    if (!deliveryEstimate && derived.category !== "delivered" && derived.category !== "returned") {
        if (derived.category === "out_for_delivery") {
            deliveryEstimate = "Out for local delivery in destination country";
        } else if (derived.category === "arrived") {
            deliveryEstimate = "At destination delivery office — awaiting delivery or pickup";
        } else if (derived.stepIndex === 2) {
            deliveryEstimate = destinationCountry
                ? `Arrived in ${destinationCountry} — undergoing customs or local sorting`
                : "Arrived in destination country — undergoing customs or local sorting";
        } else if (derived.stepIndex === 1) {
            deliveryEstimate = destinationCountry
                ? `In international transit to ${destinationCountry}`
                : "In international postal transit";
        }
    }

    return {
        status: "ok",
        result: {
            service: "upu",
            barcode: parsedBarcode || requestedBarcode.trim().toUpperCase(),
            statusLabel: derived.label,
            statusCategory: derived.category,
            originCountry,
            destinationCountry,
            mailClass,
            acceptingOffice,
            acceptingOfficeQuery,
            dateAccepted,
            deliveryOffice,
            deliveryOfficeQuery,
            receivedDate,
            deliveredDate: deliveredDate || (derived.category === "delivered" ? latestEvent?.dateTime : undefined),
            deliveryEstimate,
            notices: notices.length > 0 ? notices : undefined,
            extraFields: extraFields.length > 0 ? extraFields : undefined,
            events,
            steps,
            checkedAt: new Date().toISOString(),
        },
        nextFormState,
    };
}
