import fs from "fs";
import path from "path";
import {
    DEFAULT_RATE_CONFIG,
    INTERNATIONAL_SERVICES,
} from "../src/lib/postage-rates";
import { formatSriLankaPhone, normalizePostalCode } from "../src/lib/site";

interface RawField {
    name: string;
    value: string;
}

interface RawOffice {
    id: string;
    slug: string;
    name: string;
    postalCode?: string | null;
    latitude?: number | null;
    longitude?: number | null;
    operatingHours?: string | null;
    rmsc?: string | null;
    controllingOfficeId?: string | null;
    services?: string[];
    fields?: RawField[];
}

interface CompactSubOffice {
    slug: string;
    name: string;
    postalCode: string;
    shortCode: string;
    delivery: string;
    type: string;
}

interface NativeOffice {
    id: string;
    slug: string;
    name: string;
    postalCode: string;
    shortCode: string;
    type: string;
    grade: string;
    division: string;
    dpmg: string;
    rmsc: string;
    delivery: string;
    phone: string;
    fax: string;
    operatingHours: string;
    is24Hour: boolean;
    latitude: number | null;
    longitude: number | null;
    coordPrecision: string;
    services: string[];
    controllingSlug: string;
    controllingName: string;
    controllingCode: string;
    controllingShortCode: string;
    controlledOffices: CompactSubOffice[];
}

const rootDir = process.cwd();
const assetsDir = path.join(rootDir, "native-android", "app", "src", "main", "assets");
fs.mkdirSync(assetsDir, { recursive: true });

// 1. Export all 4,036 Sri Lanka Post offices (prefer freshly geocoded offices-enriched.json)
const enrichedSourcePath = fs.existsSync(path.join(rootDir, "src", "data", "offices-enriched.json"))
    ? path.join(rootDir, "src", "data", "offices-enriched.json")
    : path.join(rootDir, "post-office-enriched-2026-11-26.json");
const rawOfficesJson = JSON.parse(fs.readFileSync(enrichedSourcePath, "utf8"));
const rawOffices: RawOffice[] = Array.isArray(rawOfficesJson)
    ? rawOfficesJson
    : rawOfficesJson.offices || Object.values(rawOfficesJson);

const byId = new Map<string, RawOffice>();
const childrenByParentId = new Map<string, RawOffice[]>();

for (const o of rawOffices) {
    byId.set(o.id, o);
    if (o.controllingOfficeId) {
        const list = childrenByParentId.get(o.controllingOfficeId) || [];
        list.push(o);
        childrenByParentId.set(o.controllingOfficeId, list);
    }
}

function getField(o: RawOffice, name: string): string {
    return o.fields?.find((f) => f.name === name)?.value?.trim() || "";
}

const nativeOffices: NativeOffice[] = rawOffices
    .map((o) => {
        const ctrl = o.controllingOfficeId ? byId.get(o.controllingOfficeId) : undefined;
        const rawPhone = getField(o, "Telephone") || getField(o, "Phone");
        const primaryPhone = rawPhone ? formatSriLankaPhone(rawPhone.split("/")[0].trim()) : "";
        const subs = (childrenByParentId.get(o.id) || [])
            .sort((a, b) => a.name.localeCompare(b.name))
            .map((sub) => ({
                slug: sub.slug,
                name: sub.name,
                postalCode: normalizePostalCode(sub.postalCode),
                shortCode: getField(sub, "Short Code"),
                delivery: getField(sub, "Delivery"),
                type: getField(sub, "Type") || "Sub Post Office",
            }));

        return {
            id: o.id,
            slug: o.slug,
            name: o.name.trim(),
            postalCode: normalizePostalCode(o.postalCode),
            shortCode: getField(o, "Short Code"),
            type: getField(o, "Type") || "Post Office",
            grade: getField(o, "Grade"),
            division: getField(o, "Division"),
            dpmg: getField(o, "DPMG"),
            rmsc: (o.rmsc || "").trim(),
            delivery: getField(o, "Delivery"),
            phone: primaryPhone,
            fax: formatSriLankaPhone(getField(o, "Fax")),
            operatingHours: (o.operatingHours || getField(o, "Working Hours") || "").trim(),
            is24Hour: getField(o, "Is24Hour") === "true",
            latitude: typeof o.latitude === "number" ? o.latitude : null,
            longitude: typeof o.longitude === "number" ? o.longitude : null,
            coordPrecision:
                typeof (o as RawOffice & { coordPrecision?: string | null }).coordPrecision === "string"
                    ? (o as RawOffice & { coordPrecision?: string | null }).coordPrecision || ""
                    : "",
            services: Array.isArray(o.services) ? o.services.filter(Boolean) : [],
            controllingSlug: ctrl?.slug || "",
            controllingName: ctrl?.name?.trim() || "",
            controllingCode: ctrl ? normalizePostalCode(ctrl.postalCode) : "",
            controllingShortCode: ctrl ? getField(ctrl, "Short Code") : "",
            controlledOffices: subs,
        };
    })
    .sort((a, b) => a.name.localeCompare(b.name));

fs.writeFileSync(
    path.join(assetsDir, "offices.json"),
    JSON.stringify(nativeOffices),
    "utf8"
);
console.log(`Exported ${nativeOffices.length} offices to offices.json`);

// 1b. Copy compact all-Sri Lanka 66,533 villages/places dataset (.gzbin so aapt2 never decompresses/strips)
const placesGzSource = path.join(rootDir, "src", "data", "places-compact.json.gz");
if (fs.existsSync(placesGzSource)) {
    const destPlacesGz = path.join(assetsDir, "places_compact.gzbin");
    fs.copyFileSync(placesGzSource, destPlacesGz);
    const sizeMb = (fs.statSync(destPlacesGz).size / (1024 * 1024)).toFixed(2);
    console.log(`Copied places_compact.gzbin (${sizeMb} MB) into Android assets`);
}

// 2. Export exact 2026 postage tariff configuration
const ratesPayload = {
    domesticServices: DEFAULT_RATE_CONFIG.domesticServices,
    emsZones: DEFAULT_RATE_CONFIG.emsZones,
    emsCountries: DEFAULT_RATE_CONFIG.emsCountries,
    extraFees: DEFAULT_RATE_CONFIG.extraFees,
    internationalServices: INTERNATIONAL_SERVICES,
};

fs.writeFileSync(
    path.join(assetsDir, "rates_2026.json"),
    JSON.stringify(ratesPayload),
    "utf8"
);
console.log(
    `Exported ${ratesPayload.domesticServices.length} domestic services & ${ratesPayload.emsCountries.length} countries to rates_2026.json`
);

// 3. Export bundled postal guides from src/content/blog/*.md
const blogDir = path.join(rootDir, "src", "content", "blog");
interface NativeGuide {
    slug: string;
    title: string;
    excerpt: string;
    date: string;
    readingTime: number;
    category: string;
    tags: string[];
    featured: boolean;
    bodyMarkdown: string;
    sourceDomain: string;
}

function parseMarkdownFrontmatter(raw: string): { meta: Record<string, string>; body: string } {
    const match = raw.match(/^---\r?\n([\s\S]*?)\r?\n---\r?\n([\s\S]*)$/);
    if (!match) return { meta: {}, body: raw.trim() };
    const meta: Record<string, string> = {};
    for (const line of match[1].split(/\r?\n/)) {
        const idx = line.indexOf(":");
        if (idx <= 0) continue;
        const key = line.slice(0, idx).trim();
        let val = line.slice(idx + 1).trim();
        if ((val.startsWith('"') && val.endsWith('"')) || (val.startsWith("'") && val.endsWith("'"))) {
            val = val.slice(1, -1);
        }
        meta[key] = val;
    }
    return { meta, body: match[2].trim() };
}

const guides: NativeGuide[] = [];
if (fs.existsSync(blogDir)) {
    for (const file of fs.readdirSync(blogDir)) {
        if (!file.endsWith(".md")) continue;
        const slug = file.replace(/\.md$/, "");
        const raw = fs.readFileSync(path.join(blogDir, file), "utf8");
        const { meta, body } = parseMarkdownFrontmatter(raw);
        const words = body.split(/\s+/).filter(Boolean).length;
        const tagsRaw = meta.tags || "";
        const tags = tagsRaw
            .replace(/^\[|\]$/g, "")
            .split(",")
            .map((s) => s.trim().replace(/^["']|["']$/g, ""))
            .filter(Boolean);
        let category = (meta.category || "GUIDE").toUpperCase();
        if (!["ALERT", "TARIFF", "NEWS", "GUIDE"].includes(category)) {
            if (/rate|tariff|2026/i.test(slug)) category = "TARIFF";
            else category = "GUIDE";
        }
        guides.push({
            slug,
            title: meta.title || slug.replace(/-/g, " "),
            excerpt: meta.excerpt || body.slice(0, 160).replace(/[#*_`]/g, ""),
            date: meta.date || "2026-02-09",
            readingTime: Math.max(1, Math.ceil(words / 200)),
            category,
            tags,
            featured: meta.featured === "true" || slug.includes("postage-rates-2026"),
            bodyMarkdown: body,
            sourceDomain: "lankapost",
        });
    }
}
guides.sort((a, b) => (b.featured ? 1 : 0) - (a.featured ? 1 : 0) || b.date.localeCompare(a.date));

fs.writeFileSync(
    path.join(assetsDir, "guides_seed.json"),
    JSON.stringify(guides),
    "utf8"
);
console.log(`Exported ${guides.length} bundled guides to guides_seed.json`);
