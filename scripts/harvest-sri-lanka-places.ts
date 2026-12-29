/**
 * Multi-source Sri Lanka Villages, GN Divisions, DS Divisions & Geospatial Harvester.
 * Resumable & cached in `scripts/cache/places/` (git-ignored).
 *
 * Sources:
 *  1. Ministry of Home Affairs (MOHA) Trilingual GN & Village Registry (EN / SI / TA)
 *     via `vinodliyanage/lk-moha-gn-village-dataset` (MIT)
 *  2. Survey Dept of Sri Lanka / HDX OCHA COD-AB ADM1-ADM4 Boundaries
 *     (`lka_admin_boundaries.geojson.zip` -> exact interior centroids for 331 DS + 14,043 GN divisions)
 *  3. GeoNames Sri Lanka (`LK.zip`, CC-BY 4.0) — ~46,000+ populated places & features with coordinates
 *  4. Aslam Anver Sri Lanka Cities (`cities.sql`, MIT) — ~1,900+ towns/cities with postcodes & coordinates
 *  5. OpenStreetMap Overpass API — Sri Lanka `place=*` points + expanded `amenity=post_office` POIs
 *
 * Run with: npx tsx scripts/harvest-sri-lanka-places.ts
 */
import * as fs from "fs";
import * as path from "path";
import { execFileSync } from "child_process";

const CACHE_DIR = path.join(process.cwd(), "scripts", "cache", "places");
const UA = "LankaPostDirectory/2.0 (+https://github.com/toonystank/sl-post-directory)";

const URLS = {
    mohaGn: "https://raw.githubusercontent.com/vinodliyanage/lk-moha-gn-village-dataset/main/data/gn.tsv",
    mohaVillages: "https://raw.githubusercontent.com/vinodliyanage/lk-moha-gn-village-dataset/main/data/villages.tsv",
    geonamesZip: "https://download.geonames.org/export/dump/LK.zip",
    hdxGeojsonZip:
        "https://data.humdata.org/dataset/0bedcaf3-88cd-4591-b9d5-5d3220e26abf/resource/d0980336-8230-4dd7-b7f5-836bcb1c8a6c/download/lka_admin_boundaries.geojson.zip",
    srilankaCitiesSql:
        "https://raw.githubusercontent.com/aslamanver/srilanka-cities/master/cities.sql",
    srilankaDistrictsSql:
        "https://raw.githubusercontent.com/aslamanver/srilanka-cities/master/districts.sql",
};

const OVERPASS_ENDPOINTS = [
    "https://overpass-api.de/api/interpreter",
    "https://overpass.kumi.systems/api/interpreter",
    "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
];

function ensureDir(dir: string) {
    if (!fs.existsSync(dir)) fs.mkdirSync(dir, { recursive: true });
}

async function downloadFile(url: string, destPath: string, label: string): Promise<void> {
    if (fs.existsSync(destPath) && fs.statSync(destPath).size > 100) {
        console.log(`[cache] ${label} already present (${(fs.statSync(destPath).size / 1024 / 1024).toFixed(2)} MB)`);
        return;
    }
    console.log(`[fetch] Downloading ${label}...`);
    const res = await fetch(url, {
        headers: { "User-Agent": UA },
        redirect: "follow",
        signal: AbortSignal.timeout(180_000),
    });
    if (!res.ok) {
        throw new Error(`HTTP ${res.status} downloading ${label} from ${url}`);
    }
    const buf = Buffer.from(await res.arrayBuffer());
    fs.writeFileSync(destPath, buf);
    console.log(`[fetch] Saved ${label} (${(buf.length / 1024 / 1024).toFixed(2)} MB)`);
}

function extractZip(zipPath: string, outDir: string) {
    ensureDir(outDir);
    try {
        execFileSync("tar", ["-xf", zipPath, "-C", outDir], { stdio: "pipe" });
        return;
    } catch {
        // Fallback to PowerShell Expand-Archive on Windows
        execFileSync(
            "powershell",
            [
                "-NoProfile",
                "-Command",
                `Expand-Archive -LiteralPath '${zipPath.replace(/'/g, "''")}' -DestinationPath '${outDir.replace(/'/g, "''")}' -Force`,
            ],
            { stdio: "pipe" }
        );
    }
}

type Ring = [number, number][];

function ringAreaAndCentroid(ring: Ring): { area: number; lon: number; lat: number } {
    if (ring.length < 3) {
        const pt = ring[0] ?? [0, 0];
        return { area: 0, lon: pt[0], lat: pt[1] };
    }
    let signedArea2 = 0;
    let cx = 0;
    let cy = 0;
    for (let i = 0; i < ring.length - 1; i++) {
        const [x0, y0] = ring[i];
        const [x1, y1] = ring[i + 1];
        const cross = x0 * y1 - x1 * y0;
        signedArea2 += cross;
        cx += (x0 + x1) * cross;
        cy += (y0 + y1) * cross;
    }
    if (Math.abs(signedArea2) < 1e-12) {
        let sx = 0;
        let sy = 0;
        for (const [x, y] of ring) {
            sx += x;
            sy += y;
        }
        return { area: 0, lon: sx / ring.length, lat: sy / ring.length };
    }
    const factor = 1 / (3 * signedArea2);
    return {
        area: Math.abs(signedArea2) / 2,
        lon: cx * factor,
        lat: cy * factor,
    };
}

function pointInRing(lon: number, lat: number, ring: Ring): boolean {
    let inside = false;
    for (let i = 0, j = ring.length - 1; i < ring.length; j = i++) {
        const xi = ring[i][0];
        const yi = ring[i][1];
        const xj = ring[j][0];
        const yj = ring[j][1];
        const intersect =
            yi > lat !== yj > lat && lon < ((xj - xi) * (lat - yi)) / (yj - yi + 1e-15) + xi;
        if (intersect) inside = !inside;
    }
    return inside;
}

/**
 * Computes a guaranteed interior point (pole-of-inaccessibility approximation):
 * Starts with area-weighted centroid of the largest outer ring; if concave polygon places
 * centroid outside the ring, scans horizontal slices through the ring to pick the midpoint
 * of the longest interior chord so the coordinate is always physically inside the land polygon.
 */
function computeInteriorPoint(geometry: { type: string; coordinates: unknown }): {
    lat: number;
    lon: number;
    bbox: [number, number, number, number];
} | null {
    const outerRings: Ring[] = [];
    if (geometry.type === "Polygon") {
        const poly = geometry.coordinates as Ring[];
        if (poly?.[0]?.length) outerRings.push(poly[0]);
    } else if (geometry.type === "MultiPolygon") {
        const multi = geometry.coordinates as Ring[][];
        for (const poly of multi || []) {
            if (poly?.[0]?.length) outerRings.push(poly[0]);
        }
    }
    if (outerRings.length === 0) return null;

    let minLon = Infinity;
    let minLat = Infinity;
    let maxLon = -Infinity;
    let maxLat = -Infinity;
    let bestRing = outerRings[0];
    let bestMetrics = ringAreaAndCentroid(bestRing);

    for (const ring of outerRings) {
        for (const [lon, lat] of ring) {
            if (lon < minLon) minLon = lon;
            if (lon > maxLon) maxLon = lon;
            if (lat < minLat) minLat = lat;
            if (lat > maxLat) maxLat = lat;
        }
        const m = ringAreaAndCentroid(ring);
        if (m.area > bestMetrics.area) {
            bestMetrics = m;
            bestRing = ring;
        }
    }

    let finalLon = bestMetrics.lon;
    let finalLat = bestMetrics.lat;

    if (!pointInRing(finalLon, finalLat, bestRing)) {
        // Horizontal scanline chord search across the largest ring's vertical extent
        let rMinLat = Infinity;
        let rMaxLat = -Infinity;
        for (const [, lat] of bestRing) {
            if (lat < rMinLat) rMinLat = lat;
            if (lat > rMaxLat) rMaxLat = lat;
        }
        let bestWidth = -1;
        const steps = 11;
        for (let s = 1; s < steps; s++) {
            const y = rMinLat + ((rMaxLat - rMinLat) * s) / steps;
            const xs: number[] = [];
            for (let i = 0; i < bestRing.length - 1; i++) {
                const [x0, y0] = bestRing[i];
                const [x1, y1] = bestRing[i + 1];
                if ((y0 <= y && y1 > y) || (y1 <= y && y0 > y)) {
                    xs.push(x0 + ((y - y0) * (x1 - x0)) / (y1 - y0));
                }
            }
            xs.sort((a, b) => a - b);
            for (let k = 0; k + 1 < xs.length; k += 2) {
                const width = xs[k + 1] - xs[k];
                if (width > bestWidth) {
                    bestWidth = width;
                    finalLon = (xs[k] + xs[k + 1]) / 2;
                    finalLat = y;
                }
            }
        }
    }

    if (!Number.isFinite(finalLat) || !Number.isFinite(finalLon)) return null;
    return {
        lat: Number(finalLat.toFixed(6)),
        lon: Number(finalLon.toFixed(6)),
        bbox: [
            Number(minLat.toFixed(5)),
            Number(minLon.toFixed(5)),
            Number(maxLat.toFixed(5)),
            Number(maxLon.toFixed(5)),
        ],
    };
}

export interface HdxAdminCentroid {
    level: 2 | 3 | 4;
    pcode: string;
    srcId?: string;
    name: string;
    nameSi?: string;
    nameTa?: string;
    gnCode?: string;
    dsDivision?: string;
    dsPcode?: string;
    dsSrcId?: string;
    district?: string;
    districtPcode?: string;
    province?: string;
    lat: number;
    lon: number;
    bbox: [number, number, number, number];
    areaSqKm?: number;
}

function pickProp(props: Record<string, unknown>, keys: string[]): string {
    for (const k of keys) {
        const v = props[k];
        if (typeof v === "string" && v.trim()) return v.trim();
        if (typeof v === "number" && Number.isFinite(v)) return String(v);
    }
    // Case-insensitive fallback
    const lowerMap = new Map(Object.entries(props).map(([k, v]) => [k.toLowerCase(), v]));
    for (const k of keys) {
        const v = lowerMap.get(k.toLowerCase());
        if (typeof v === "string" && v.trim()) return v.trim();
        if (typeof v === "number" && Number.isFinite(v)) return String(v);
    }
    return "";
}

function processHdxGeojsonFiles(extractDir: string) {
    const outAdm2 = path.join(CACHE_DIR, "hdx-adm2-centroids.json");
    const outAdm3 = path.join(CACHE_DIR, "hdx-adm3-centroids.json");
    const outAdm4 = path.join(CACHE_DIR, "hdx-adm4-centroids.json");

    if (fs.existsSync(outAdm2) && fs.existsSync(outAdm3) && fs.existsSync(outAdm4)) {
        console.log("[cache] HDX ADM2/ADM3/ADM4 centroids already extracted.");
        return;
    }

    const files = fs.readdirSync(extractDir).filter((f) => f.toLowerCase().endsWith(".geojson") || f.toLowerCase().endsWith(".json"));
    console.log("[hdx] Extracted GeoJSON files:", files);

    const processLevel = (level: 2 | 3 | 4, outPath: string) => {
        const match = files.find((f) => new RegExp(`adm(?:in)?${level}\\b`, "i").test(f));
        if (!match) {
            throw new Error(`Could not find ADM${level} GeoJSON in ${files.join(", ")}`);
        }
        const fullPath = path.join(extractDir, match);
        console.log(`[hdx] Parsing ${match} (${(fs.statSync(fullPath).size / 1024 / 1024).toFixed(1)} MB)...`);
        const raw = JSON.parse(fs.readFileSync(fullPath, "utf8")) as {
            features?: Array<{
                properties: Record<string, unknown>;
                geometry: { type: string; coordinates: unknown } | null;
            }>;
        };
        const features = raw.features || [];
        if (features.length > 0) {
            console.log(`[hdx] ADM${level} sample properties:`, Object.keys(features[0].properties || {}));
        }

        const out: HdxAdminCentroid[] = [];
        for (const feat of features) {
            if (!feat.geometry) continue;
            const pt = computeInteriorPoint(feat.geometry);
            if (!pt) continue;
            const p = feat.properties || {};

            const province = pickProp(p, ["adm1_name", "ADM1_EN", "ADM1_NAME", "PROVINCE_N", "PROVINCE"]);
            const district = pickProp(p, ["adm2_name", "ADM2_EN", "ADM2_NAME", "DISTRICT_N", "DISTRICT"]);
            const districtPcode = pickProp(p, ["adm2_pcode", "ADM2_PCODE"]);
            const dsDivision = pickProp(p, ["adm3_name", "ADM3_EN", "ADM3_NAME", "DSD_N", "DS_DIV"]);
            const dsPcode = pickProp(p, ["adm3_pcode", "ADM3_PCODE"]);
            const dsSrcId = pickProp(p, ["adm3_srcid", "ADM3_SRCID"]);
            const gnName = pickProp(p, ["adm4_name", "ADM4_EN", "ADM4_NAME", "GND_N", "GN_NAME"]);
            const gnPcode = pickProp(p, ["adm4_pcode", "ADM4_PCODE"]);
            const gnCode = pickProp(p, ["adm4_ref_name", "GND_NO", "GN_NO", "ADM4_REF", "GND_C"]);
            const srcId = pickProp(p, [`adm${level}_srcid`, `ADM${level}_SRCID`]);
            const nameSi = pickProp(p, [`adm${level}_name1`, `ADM${level}_SI`]);
            const nameTa = pickProp(p, [`adm${level}_name2`, `ADM${level}_TA`]);
            const areaRaw = Number(pickProp(p, ["area_sqkm", "AREA_SQKM", "Shape_Area"]));

            const name = level === 4 ? gnName : level === 3 ? dsDivision : district;
            const pcode = level === 4 ? gnPcode : level === 3 ? dsPcode : districtPcode;
            if (!name) continue;

            out.push({
                level,
                pcode,
                ...(srcId ? { srcId } : {}),
                name,
                ...(nameSi ? { nameSi } : {}),
                ...(nameTa ? { nameTa } : {}),
                ...(level === 4 && gnCode ? { gnCode } : {}),
                ...(dsDivision ? { dsDivision } : {}),
                ...(dsPcode ? { dsPcode } : {}),
                ...(dsSrcId ? { dsSrcId } : {}),
                ...(district ? { district } : {}),
                ...(districtPcode ? { districtPcode } : {}),
                ...(province ? { province } : {}),
                lat: pt.lat,
                lon: pt.lon,
                bbox: pt.bbox,
                ...(Number.isFinite(areaRaw) && areaRaw > 0 ? { areaSqKm: Number(areaRaw.toFixed(3)) } : {}),
            });
        }

        fs.writeFileSync(outPath, JSON.stringify(out), "utf8");
        console.log(`[hdx] Wrote ${out.length} ADM${level} centroids -> ${path.basename(outPath)}`);
    };

    processLevel(2, outAdm2);
    processLevel(3, outAdm3);
    processLevel(4, outAdm4);
}

async function queryOverpass(query: string, outPath: string, label: string) {
    if (fs.existsSync(outPath) && fs.statSync(outPath).size > 1000) {
        console.log(`[cache] ${label} already cached (${(fs.statSync(outPath).size / 1024).toFixed(0)} KB)`);
        return;
    }
    for (const endpoint of OVERPASS_ENDPOINTS) {
        try {
            console.log(`[overpass] Fetching ${label} from ${endpoint}...`);
            const res = await fetch(endpoint, {
                method: "POST",
                headers: {
                    "User-Agent": UA,
                    "Content-Type": "application/x-www-form-urlencoded",
                },
                body: `data=${encodeURIComponent(query)}`,
                signal: AbortSignal.timeout(120_000),
            });
            if (!res.ok) {
                console.warn(`[overpass] ${endpoint} returned HTTP ${res.status}`);
                continue;
            }
            const text = await res.text();
            const parsed = JSON.parse(text) as { elements?: unknown[] };
            if (!Array.isArray(parsed.elements) || parsed.elements.length === 0) {
                console.warn(`[overpass] ${endpoint} returned 0 elements`);
                continue;
            }
            fs.writeFileSync(outPath, text, "utf8");
            console.log(`[overpass] Saved ${parsed.elements.length} elements -> ${path.basename(outPath)}`);
            return;
        } catch (err) {
            console.warn(`[overpass] Failed on ${endpoint}:`, err instanceof Error ? err.message : err);
        }
    }
    console.warn(`[overpass] WARNING: Could not fetch ${label}; continuing without it.`);
}

async function main() {
    ensureDir(CACHE_DIR);

    // 1. Download MOHA Trilingual GN & Villages TSVs + GeoNames + srilanka-cities in parallel
    await Promise.all([
        downloadFile(URLS.mohaGn, path.join(CACHE_DIR, "moha-gn.tsv"), "MOHA GN Divisions TSV"),
        downloadFile(URLS.mohaVillages, path.join(CACHE_DIR, "moha-villages.tsv"), "MOHA Villages TSV"),
        downloadFile(URLS.geonamesZip, path.join(CACHE_DIR, "geonames-lk.zip"), "GeoNames LK.zip"),
        downloadFile(URLS.srilankaCitiesSql, path.join(CACHE_DIR, "srilanka-cities.sql"), "SriLanka Cities SQL"),
        downloadFile(URLS.srilankaDistrictsSql, path.join(CACHE_DIR, "srilanka-districts.sql"), "SriLanka Districts SQL"),
    ]);

    // Extract GeoNames LK.txt
    const geonamesOutDir = path.join(CACHE_DIR, "geonames");
    if (!fs.existsSync(path.join(geonamesOutDir, "LK.txt"))) {
        console.log("[extract] Extracting GeoNames LK.zip...");
        extractZip(path.join(CACHE_DIR, "geonames-lk.zip"), geonamesOutDir);
    }

    // 2. Download & extract HDX COD-AB GeoJSON boundaries (ADM1-ADM4) -> centroids
    const hdxAdm4Out = path.join(CACHE_DIR, "hdx-adm4-centroids.json");
    if (!fs.existsSync(hdxAdm4Out)) {
        const hdxZip = path.join(CACHE_DIR, "hdx-cod-ab-lka.geojson.zip");
        await downloadFile(URLS.hdxGeojsonZip, hdxZip, "HDX Sri Lanka ADM1-ADM4 GeoJSON");
        const hdxExtractDir = path.join(CACHE_DIR, "hdx-geojson");
        if (!fs.existsSync(hdxExtractDir) || fs.readdirSync(hdxExtractDir).length === 0) {
            console.log("[extract] Extracting HDX GeoJSON zip...");
            extractZip(hdxZip, hdxExtractDir);
        }
        processHdxGeojsonFiles(hdxExtractDir);
    } else {
        console.log("[cache] HDX ADM2/ADM3/ADM4 centroids already ready.");
    }

    // 3. Overpass API: Sri Lanka populated places + expanded post offices
    const placesQuery = `
[out:json][timeout:90];
area["ISO3166-1"="LK"][admin_level=2]->.lk;
(
  node["place"~"^(city|town|village|hamlet|suburb|neighbourhood|quarter|locality|isolated_dwelling)$"](area.lk);
  way["place"~"^(city|town|village|hamlet|suburb|neighbourhood|quarter|locality)$"](area.lk);
);
out center tags;
`;
    await queryOverpass(placesQuery, path.join(CACHE_DIR, "osm-places.json"), "OSM Sri Lanka Places");

    const postOfficeQuery = `
[out:json][timeout:90];
area["ISO3166-1"="LK"][admin_level=2]->.lk;
(
  node["amenity"="post_office"](area.lk);
  way["amenity"="post_office"](area.lk);
  relation["amenity"="post_office"](area.lk);
  node["name"~"Post Office|Sub Post Office|තැපැල් කාර්යාලය|அஞ்சல் நிலையம்",i](area.lk);
  way["name"~"Post Office|Sub Post Office|තැපැල් කාර්යාලය|அஞ்சல் நிலையம்",i](area.lk);
);
out center tags;
`;
    await queryOverpass(
        postOfficeQuery,
        path.join(CACHE_DIR, "osm-post-offices-v2.json"),
        "OSM Sri Lanka Expanded Post Offices"
    );

    console.log("\n=== Harvest Complete ===");
    for (const f of fs.readdirSync(CACHE_DIR)) {
        const full = path.join(CACHE_DIR, f);
        const st = fs.statSync(full);
        if (st.isFile()) {
            console.log(`  ${f}: ${(st.size / 1024 / 1024).toFixed(2)} MB`);
        }
    }
}

main().catch((err) => {
    console.error("Harvest failed:", err);
    process.exit(1);
});
