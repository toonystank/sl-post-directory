import fs from "fs";
import path from "path";
import { createRequire } from "module";
import { normalizePostalCode } from "./site";
import {
    buildSearchableOfficeMeta,
    compareRankedOfficeResults,
    computeSearchSuggestions,
    prepareOfficeQuery,
    scoreOfficeMatch,
    toSriLankanPhonetic,
    toSriLankanPhoneticLoose,
    type RankedOfficeResult,
    type SearchableOfficeMeta,
    type SearchSuggestionHint,
} from "./office-search";

export interface LocalOfficeField {
    id: string;
    officeId: string;
    name: string;
    value: string;
}

export interface LocalOfficePhoto {
    id: string;
    url: string;
    caption: string | null;
}

export interface LocalOfficeReview {
    id: string;
    rating: number;
    content: string;
    authorName: string;
    createdAt: Date;
}

export interface LocalOfficeLink {
    id: string;
    slug: string;
    name: string;
    postalCode: string;
    shortCode?: string;
    delivery?: string;
    type?: string;
    phone?: string;
    rmsc?: string | null;
}

export interface LocalOfficeRecord {
    id: string;
    name: string;
    slug: string;
    postalCode: string;
    operatingHours: string | null;
    services: string[];
    rmsc: string | null;
    latitude: number | null;
    longitude: number | null;
    coordPrecision: string | null;
    createdAt: Date;
    updatedAt: Date;
    controllingOfficeId: string | null;
    fields: LocalOfficeField[];
    photos: LocalOfficePhoto[];
    reviews: LocalOfficeReview[];
    controllingOffice: LocalOfficeLink | null;
    controlledOffices: LocalOfficeLink[];
}

interface EnrichedCompactRecord {
    id: string;
    slug: string;
    name: string;
    postalCode: string;
    operatingHours?: string | null;
    services?: string[];
    rmsc?: string | null;
    latitude?: number | null;
    longitude?: number | null;
    coordPrecision?: string | null;
    controllingOfficeId?: string | null;
    fields: { name: string; value: string; type?: string }[];
}

interface IndexedLocalOffice {
    record: LocalOfficeRecord;
    meta: SearchableOfficeMeta;
    nameLower: string;
    baseSlug: string;
    codeLower: string;
    shortCodeLower: string;
    firstChar: string;
    divisionLower: string;
    typeLower: string;
    deliveryLower: string;
    gradeLower: string;
    rmscLower: string;
    fieldsLower: string[];
    servicesLower: Set<string>;
}

interface SqliteRow {
    id: string | number;
    name: string;
    postalCode: string;
    createdAt: number | string | null;
    updatedAt: number | string | null;
}

interface SqliteStatement {
    all: (...params: unknown[]) => SqliteRow[];
}

interface SqliteDatabase {
    prepare: (sql: string) => SqliteStatement;
    close: () => void;
}

interface SqliteModule {
    DatabaseSync: new (
        filename: string,
        options?: { open?: boolean; readOnly?: boolean }
    ) => SqliteDatabase;
}

let cachedOffices: LocalOfficeRecord[] | null = null;
let cachedIndex: IndexedLocalOffice[] | null = null;
let slugMap: Map<string, LocalOfficeRecord> | null = null;
let idMap: Map<string, LocalOfficeRecord> | null = null;

function createBaseSlug(name: string): string {
    return name
        .toLowerCase()
        .replace(/[^a-z0-9]+/g, "-")
        .replace(/^-+|-+$/g, "");
}

function getSqliteModule(): SqliteModule | null {
    const proc = process as unknown as {
        getBuiltinModule?: (id: string) => unknown;
    };
    const builtin = proc.getBuiltinModule?.("node:sqlite") as SqliteModule | undefined;
    if (builtin?.DatabaseSync) {
        return builtin;
    }

    try {
        const nodeRequire = createRequire(path.join(process.cwd(), "package.json"));
        const modName = "node:sqlite";
        const loaded = nodeRequire(modName) as SqliteModule | undefined;
        if (loaded?.DatabaseSync) {
            return loaded;
        }
    } catch {
        return null;
    }

    return null;
}

function buildSearchIndex(offices: LocalOfficeRecord[]): void {
    const slugs = new Map<string, LocalOfficeRecord>();
    const ids = new Map<string, LocalOfficeRecord>();

    cachedIndex = offices.map((record) => {
        ids.set(String(record.id), record);
        slugs.set(record.slug, record);
        const base = createBaseSlug(record.name);
        if (base && !slugs.has(base)) {
            slugs.set(base, record);
        }

        const getField = (name: string) =>
            record.fields.find((f) => f.name === name)?.value?.trim() || "";

        const division = getField("Division");
        const type = getField("Type");
        const grade = getField("Grade");
        const shortCode = getField("Short Code");

        return {
            record,
            meta: buildSearchableOfficeMeta({
                id: record.id,
                slug: record.slug,
                name: record.name,
                postalCode: record.postalCode,
                shortCode,
                division,
                type,
                grade,
            }),
            nameLower: record.name.toLowerCase(),
            baseSlug: base,
            codeLower: record.postalCode.toLowerCase(),
            shortCodeLower: shortCode.toLowerCase(),
            firstChar: record.name.charAt(0).toUpperCase(),
            divisionLower: division.toLowerCase(),
            typeLower: type.toLowerCase(),
            deliveryLower: getField("Delivery").toLowerCase(),
            gradeLower: grade.toLowerCase(),
            rmscLower: (record.rmsc || "").toLowerCase(),
            fieldsLower: record.fields.map((f) => f.value.toLowerCase()),
            servicesLower: new Set(record.services.map((s) => s.toLowerCase())),
        };
    });

    slugMap = slugs;
    idMap = ids;
}

function buildSlugDisambiguated(name: string, postalCode: string, rowId: string, usedSlugs: Set<string>): string {
    const baseSlug = createBaseSlug(name) || rowId.toLowerCase();
    let slug = baseSlug;
    if (usedSlugs.has(slug)) {
        const withPostal = `${baseSlug}-${postalCode || rowId.slice(0, 6)}`;
        slug = usedSlugs.has(withPostal) ? `${withPostal}-${rowId.slice(0, 6)}` : withPostal;
    }
    usedSlugs.add(slug);
    return slug;
}

function toDisplayCase(raw: string): string {
    return raw
        .toLowerCase()
        .replace(/\b([a-z])/g, (_, ch: string) => ch.toUpperCase())
        .replace(/\bGpo\b/g, "GPO")
        .replace(/\bRmsc\b/g, "RMSC")
        .replace(/\bSpo\b/g, "SPO");
}

function loadOfficesFromEnrichedJson(enrichedPath: string): LocalOfficeRecord[] {
    const raw = JSON.parse(fs.readFileSync(enrichedPath, "utf8")) as EnrichedCompactRecord[];
    const now = new Date();
    const records: LocalOfficeRecord[] = raw.map((item) => ({
        id: item.id,
        name: item.name,
        slug: item.slug,
        postalCode: normalizePostalCode(item.postalCode),
        operatingHours: item.operatingHours ?? null,
        services: Array.isArray(item.services) ? item.services : [],
        rmsc: item.rmsc ?? null,
        latitude: typeof item.latitude === "number" ? item.latitude : null,
        longitude: typeof item.longitude === "number" ? item.longitude : null,
        coordPrecision: item.coordPrecision ?? null,
        createdAt: now,
        updatedAt: now,
        controllingOfficeId: item.controllingOfficeId ?? null,
        fields: (item.fields || []).map((f, idx) => ({
            id: `${item.id}-f${idx}`,
            officeId: item.id,
            name: f.name,
            value: f.value,
        })),
        photos: [],
        reviews: [],
        controllingOffice: null,
        controlledOffices: [],
    }));

    const byId = new Map(records.map((r) => [r.id, r]));
    const getFieldVal = (rec: LocalOfficeRecord, name: string) =>
        rec.fields.find((f) => f.name === name)?.value?.trim();

    for (const rec of records) {
        if (rec.controllingOfficeId && byId.has(rec.controllingOfficeId)) {
            const parent = byId.get(rec.controllingOfficeId)!;
            rec.controllingOffice = {
                id: parent.id,
                slug: parent.slug,
                name: parent.name,
                postalCode: parent.postalCode,
                shortCode: getFieldVal(parent, "Short Code"),
                delivery: getFieldVal(parent, "Delivery"),
                type: getFieldVal(parent, "Type"),
                phone: getFieldVal(parent, "Phone") || getFieldVal(parent, "Telephone"),
                rmsc: parent.rmsc,
            };
            parent.controlledOffices.push({
                id: rec.id,
                slug: rec.slug,
                name: rec.name,
                postalCode: rec.postalCode,
                shortCode: getFieldVal(rec, "Short Code"),
                delivery: getFieldVal(rec, "Delivery"),
                type: getFieldVal(rec, "Type"),
            });
        }
    }

    for (const rec of records) {
        if (rec.controlledOffices.length > 1) {
            rec.controlledOffices.sort((a, b) => a.name.localeCompare(b.name));
        }
    }

    records.sort((a, b) => a.name.localeCompare(b.name));
    return records;
}

/**
 * Fallback loader preferring `src/data/offices-enriched.json` when available,
 * otherwise `src/data/offices-fallback.json` + `src/data/postal-codes-fallback.json`.
 */
function loadOfficesFromBundledJson(): LocalOfficeRecord[] {
    const enrichedPath = path.join(process.cwd(), "src", "data", "offices-enriched.json");
    if (fs.existsSync(enrichedPath)) {
        try {
            const loaded = loadOfficesFromEnrichedJson(enrichedPath);
            if (loaded.length > 0) return loaded;
        } catch {
            // Fall through to legacy fallback
        }
    }

    const data10Path = path.join(process.cwd(), "src", "data", "offices-fallback.json");
    const scrapedPath = path.join(process.cwd(), "src", "data", "postal-codes-fallback.json");

    let scrapedMap: Record<string, string> = {};
    if (fs.existsSync(scrapedPath)) {
        try {
            const rawScraped = JSON.parse(fs.readFileSync(scrapedPath, "utf8")) as unknown;
            if (rawScraped && typeof rawScraped === "object") {
                for (const [k, v] of Object.entries(rawScraped as Record<string, unknown>)) {
                    if (typeof v === "string") {
                        const code = normalizePostalCode(v);
                        if (code) scrapedMap[k.trim().toUpperCase()] = code;
                    }
                }
            }
        } catch {
            scrapedMap = {};
        }
    }

    const rawEntries: Array<{
        name: string;
        postalCode: string;
        division?: string;
        phone?: string;
        delivery?: string;
    }> = [];
    const seenUpperNames = new Set<string>();

    if (fs.existsSync(data10Path)) {
        try {
            const parsed = JSON.parse(fs.readFileSync(data10Path, "utf8")) as {
                Main?: Array<Record<string, unknown>>;
            };
            const mainRows = Array.isArray(parsed?.Main) ? parsed.Main : [];
            for (const item of mainRows) {
                const rawName = typeof item["Office Name"] === "string" ? item["Office Name"] : "";
                if (!rawName.trim()) continue;

                const cleanName = rawName
                    .replace(/\([^)]*\)/g, " ")
                    .replace(/\s+/g, " ")
                    .replace(/^\/\s*|\s*\/$/g, "")
                    .trim();
                if (!cleanName) continue;

                const nameCodeMatch = rawName.match(/\(\s*(\d{5})\s*\)/);
                const fromName = nameCodeMatch?.[1] ?? "";
                const fromScraped = scrapedMap[cleanName.toUpperCase()] ?? "";
                const rawPoCode =
                    typeof item["PO Code"] === "string" || typeof item["PO Code"] === "number"
                        ? String(item["PO Code"])
                        : "";
                const postalCode =
                    fromName || fromScraped || normalizePostalCode(rawPoCode) || "";

                if (seenUpperNames.has(cleanName.toUpperCase()) && !postalCode) continue;
                seenUpperNames.add(cleanName.toUpperCase());

                const ds = typeof item["DS"] === "string" ? item["DS"].trim() : "";
                const phone = typeof item["Te. No"] === "string" ? item["Te. No"].trim() : "";
                const delivery =
                    typeof item["Delivery / Non Delivery"] === "string"
                        ? item["Delivery / Non Delivery"].trim()
                        : "";

                rawEntries.push({
                    name: cleanName,
                    postalCode,
                    division: ds || undefined,
                    phone: phone || undefined,
                    delivery: delivery || undefined,
                });
            }
        } catch {
            // Fall through to scraped_codes entries
        }
    }

    for (const [upperName, code] of Object.entries(scrapedMap)) {
        if (seenUpperNames.has(upperName)) continue;
        seenUpperNames.add(upperName);
        rawEntries.push({
            name: toDisplayCase(upperName),
            postalCode: code,
        });
    }

    rawEntries.sort((a, b) => a.name.localeCompare(b.name));

    const now = new Date();
    const usedSlugs = new Set<string>();
    return rawEntries.map((entry, idx) => {
        const rowId = `local-${idx}`;
        const slug = buildSlugDisambiguated(entry.name, entry.postalCode, rowId, usedSlugs);
        const fields: LocalOfficeField[] = [
            {
                id: `${rowId}-type`,
                officeId: rowId,
                name: "Type",
                value: "Post Office",
            },
            {
                id: `${rowId}-hours`,
                officeId: rowId,
                name: "Working Hours",
                value: "Mon–Fri 8:30 AM – 4:30 PM · Sat 8:30 AM – 1:00 PM",
            },
        ];
        if (entry.division) {
            fields.push({
                id: `${rowId}-div`,
                officeId: rowId,
                name: "Division",
                value: entry.division,
            });
        }
        if (entry.phone) {
            fields.push({
                id: `${rowId}-phone`,
                officeId: rowId,
                name: "Phone",
                value: entry.phone,
            });
        }
        if (entry.delivery) {
            fields.push({
                id: `${rowId}-delivery`,
                officeId: rowId,
                name: "Delivery",
                value: entry.delivery,
            });
        }

        return {
            id: rowId,
            name: entry.name,
            slug,
            postalCode: entry.postalCode,
            operatingHours: "Mon–Fri 8:30 AM – 4:30 PM · Sat 8:30 AM – 1:00 PM",
            services: [],
            rmsc: null,
            latitude: null,
            longitude: null,
            coordPrecision: null,
            createdAt: now,
            updatedAt: now,
            controllingOfficeId: null,
            fields,
            photos: [],
            reviews: [],
            controllingOffice: null,
            controlledOffices: [],
        };
    });
}

export function loadLocalOffices(): LocalOfficeRecord[] {
    if (cachedOffices !== null) {
        return cachedOffices;
    }

    const loadBundled = () => {
        const offices = loadOfficesFromBundledJson();
        cachedOffices = offices;
        buildSearchIndex(offices);
        return cachedOffices;
    };

    // Always prefer enriched JSON when it exists over legacy dev.db
    const enrichedPath = path.join(process.cwd(), "src", "data", "offices-enriched.json");
    if (fs.existsSync(enrichedPath)) {
        return loadBundled();
    }

    const dbPath = path.join(process.cwd(), "prisma", "dev.db");
    if (!fs.existsSync(dbPath)) {
        return loadBundled();
    }

    const sqliteMod = getSqliteModule();
    if (!sqliteMod) {
        return loadBundled();
    }

    let db: SqliteDatabase | null = null;
    try {
        db = new sqliteMod.DatabaseSync(dbPath, { open: true, readOnly: true });
        const rows = db
            .prepare("SELECT id, name, postalCode, createdAt, updatedAt FROM PostOffice ORDER BY name ASC")
            .all();

        if (rows.length === 0) {
            return loadBundled();
        }

        const usedSlugs = new Set<string>();
        const offices: LocalOfficeRecord[] = rows.map((row) => {
            const rowId = String(row.id);
            const slug = buildSlugDisambiguated(row.name, row.postalCode, rowId, usedSlugs);

            const createdMs = Number(row.createdAt);
            const updatedMs = Number(row.updatedAt);

            return {
                id: rowId,
                name: row.name,
                slug,
                postalCode: normalizePostalCode(row.postalCode),
                operatingHours: null,
                services: [],
                rmsc: null,
                latitude: null,
                longitude: null,
                coordPrecision: null,
                createdAt: Number.isFinite(createdMs) && createdMs > 0 ? new Date(createdMs) : new Date(),
                updatedAt: Number.isFinite(updatedMs) && updatedMs > 0 ? new Date(updatedMs) : new Date(),
                controllingOfficeId: null,
                fields: [
                    {
                        id: `${rowId}-type`,
                        officeId: rowId,
                        name: "Type",
                        value: "Post Office",
                    },
                    {
                        id: `${rowId}-hours`,
                        officeId: rowId,
                        name: "Working Hours",
                        value: "Mon–Fri 8:30 AM – 4:30 PM · Sat 8:30 AM – 1:00 PM",
                    },
                ],
                photos: [],
                reviews: [],
                controllingOffice: null,
                controlledOffices: [],
            };
        });

        cachedOffices = offices;
        buildSearchIndex(offices);
        return cachedOffices;
    } catch {
        return loadBundled();
    } finally {
        try {
            db?.close();
        } catch {
            // Ignore close errors
        }
    }
}

export function queryLocalOffices(params: {
    q?: string;
    letter?: string;
    mode?: string;
    service?: string;
    division?: string;
    officeType?: string;
    is24Hour?: boolean;
    delivery?: "yes" | "no" | null;
    rmsc?: string | null;
    cursor?: number;
    limit?: number;
}): {
    offices: LocalOfficeRecord[];
    total: number;
    nextCursor: number | null;
    topMatchScore?: number | null;
    topMatchKind?: string | null;
    suggestions?: SearchSuggestionHint[];
} {
    loadLocalOffices();
    let filtered = cachedIndex ?? [];

    const letter = params.letter?.trim() || "";
    if (letter && letter.toLowerCase() !== "all") {
        const letterUpper = letter.charAt(0).toUpperCase();
        filtered = filtered.filter((item) => item.firstChar === letterUpper);
    }

    const service = params.service?.trim() || "";
    if (service) {
        const serviceLower = service.toLowerCase();
        filtered = filtered.filter(
            (item) =>
                item.servicesLower.has(serviceLower) ||
                item.fieldsLower.some((val) => val.includes(serviceLower))
        );
    }

    const division = params.division?.trim().toLowerCase() || "";
    if (division) {
        filtered = filtered.filter((item) => item.divisionLower === division);
    }

    const officeType = params.officeType?.trim().toLowerCase() || "";
    if (officeType) {
        if (officeType === "supra post office") {
            filtered = filtered.filter(
                (item) => item.gradeLower.includes("supra") || item.typeLower === "supra post office"
            );
        } else {
            filtered = filtered.filter((item) => item.typeLower === officeType);
        }
    }

    if (params.is24Hour) {
        filtered = filtered.filter((item) =>
            item.record.fields.some((f) => f.name === "Is24Hour" && f.value === "true")
        );
    }

    if (params.delivery === "yes") {
        filtered = filtered.filter((item) => item.deliveryLower === "yes");
    } else if (params.delivery === "no") {
        filtered = filtered.filter((item) => item.deliveryLower === "no");
    }

    const rmsc = params.rmsc?.trim().toLowerCase() || "";
    if (rmsc) {
        filtered = filtered.filter((item) => item.rmscLower.includes(rmsc));
    }

    const cursor = Math.max(0, params.cursor ?? 0);
    const limit = Math.min(Math.max(params.limit ?? 12, 1), 100);
    const q = params.q?.trim() || "";
    let topMatchScore: number | null = null;
    let topMatchKind: string | null = null;
    let suggestions: SearchSuggestionHint[] | undefined;

    if (q) {
        const mode: "name" | "division" = params.mode === "division" ? "division" : "name";
        const pq = prepareOfficeQuery(q);
        const scored: RankedOfficeResult<IndexedLocalOffice>[] = [];

        for (const item of filtered) {
            const match = scoreOfficeMatch(item.meta, pq, mode);
            if (match) {
                scored.push({
                    item,
                    meta: item.meta,
                    score: match.score,
                    matchKind: match.matchKind,
                    isCorrection: match.isCorrection,
                });
            }
        }

        scored.sort(compareRankedOfficeResults);
        topMatchScore = scored[0]?.score ?? null;
        topMatchKind = scored[0]?.matchKind ?? null;
        filtered = scored.map((s) => s.item);

        if (mode === "name" && cursor === 0) {
            const hints = computeSearchSuggestions(pq, scored, 2);
            if (hints.length > 0) {
                suggestions = hints;
            }
        }
    }

    const total = filtered.length;
    const offices = filtered.slice(cursor, cursor + limit).map((item) => item.record);
    const nextCursor = cursor + limit < total ? cursor + limit : null;

    return {
        offices,
        total,
        nextCursor,
        ...(q ? { topMatchScore, topMatchKind } : {}),
        ...(suggestions ? { suggestions } : {}),
    };
}

export function autocompleteLocalOffices(q: string, mode = "name"): string[] {
    const trimmed = q.trim();
    if (!trimmed) return [];

    loadLocalOffices();
    const index = cachedIndex ?? [];
    const pq = prepareOfficeQuery(trimmed);
    if (!pq.qLower) return [];

    if (mode === "division") {
        const seen = new Set<string>();
        const scoredDivs: Array<{ div: string; score: number }> = [];
        for (const item of index) {
            const div = item.meta.division;
            if (!div || seen.has(div)) continue;
            seen.add(div);
            const lower = item.meta.divisionLower;
            const compact = item.meta.divisionCompact;
            const strict = toSriLankanPhonetic(compact);
            const loose = toSriLankanPhoneticLoose(strict);
            if (lower === pq.qLower || compact === pq.qCompact) {
                scoredDivs.push({ div, score: 1000 });
            } else if (pq.qStrict.length >= 3 && strict === pq.qStrict) {
                scoredDivs.push({ div, score: 900 });
            } else if (lower.startsWith(pq.qLower) || (pq.qCompact.length >= 2 && compact.startsWith(pq.qCompact))) {
                scoredDivs.push({ div, score: 800 });
            } else if (pq.qStrict.length >= 3 && strict.startsWith(pq.qStrict)) {
                scoredDivs.push({ div, score: 720 });
            } else if (lower.includes(pq.qLower) || (pq.qCompact.length >= 3 && compact.includes(pq.qCompact))) {
                scoredDivs.push({ div, score: 600 });
            } else if (pq.qLoose.length >= 4 && (loose === pq.qLoose || loose.startsWith(pq.qLoose))) {
                scoredDivs.push({ div, score: 560 });
            }
        }
        scoredDivs.sort((a, b) => (b.score !== a.score ? b.score - a.score : a.div.localeCompare(b.div)));
        return scoredDivs.slice(0, 5).map((d) => d.div);
    }

    const searchMode: "name" | "all" = mode === "all" ? "all" : "name";
    const scored: RankedOfficeResult<IndexedLocalOffice>[] = [];
    for (const item of index) {
        const match = scoreOfficeMatch(item.meta, pq, searchMode);
        if (!match) continue;
        if (searchMode === "name" && match.matchKind === "division") continue;
        scored.push({
            item,
            meta: item.meta,
            score: match.score,
            matchKind: match.matchKind,
            isCorrection: match.isCorrection,
        });
    }
    scored.sort(compareRankedOfficeResults);

    const suggestions: string[] = [];
    const seen = new Set<string>();
    for (const entry of scored) {
        const office = entry.item.record;
        const label =
            pq.isNumeric && office.postalCode
                ? `${office.name} (${office.postalCode})`
                : office.name;
        if (!seen.has(label)) {
            seen.add(label);
            suggestions.push(label);
            if (suggestions.length >= 5) return suggestions;
        }
    }

    return suggestions;
}

export function getLocalOfficeBySlug(slug: string): LocalOfficeRecord | null {
    loadLocalOffices();
    return slugMap?.get(slug) ?? null;
}

export function getLocalOfficeById(id: string): LocalOfficeRecord | null {
    loadLocalOffices();
    return idMap?.get(String(id)) ?? null;
}

export function getLocalOfficesByDivision(division: string): LocalOfficeRecord[] {
    const target = division.trim().toLowerCase();
    if (!target) return [];
    loadLocalOffices();
    const index = cachedIndex ?? [];
    return index
        .filter((item) => item.divisionLower === target)
        .map((item) => item.record);
}

export function getLocalDivisionNames(): string[] {
    loadLocalOffices();
    const index = cachedIndex ?? [];
    const seen = new Set<string>();
    const names: string[] = [];
    for (const item of index) {
        const div = item.record.fields.find((f) => f.name === "Division")?.value?.trim();
        if (div && !seen.has(div.toLowerCase())) {
            seen.add(div.toLowerCase());
            names.push(div);
        }
    }
    return names.sort((a, b) => a.localeCompare(b));
}
