/**
 * Idempotent PostgreSQL bulk importer for all 66,500+ Sri Lanka Places (Villages, GN Divisions,
 * DS Divisions, Towns, Estates) with precomputed Top-5 nearest post offices.
 *
 * Reads `scripts/cache/places/sri-lanka-places-enriched.json` (or falls back to
 * `src/data/places-compact.json.gz` via `local-places.ts` loader!).
 *
 * Dry run: npx tsx scripts/apply-places-data.ts
 * Apply:   npx tsx scripts/apply-places-data.ts --apply
 */
import * as fs from "fs";
import * as path from "path";
import * as crypto from "crypto";
import { PrismaClient } from "@prisma/client";
import type { NearestOfficeResult } from "../src/lib/geo-nearest";
import { getAllLocalPlacesForImport } from "../src/lib/local-places";
import type { BuiltPlaceRecord } from "./build-sri-lanka-places";

type EnrichedPlace = Omit<BuiltPlaceRecord, "sources"> & {
    nearestOffices: NearestOfficeResult[];
};

const apply = process.argv.includes("--apply");

function deterministicId(slug: string): string {
    return "pl_" + crypto.createHash("sha1").update(slug).digest("hex").slice(0, 22);
}

async function main() {
    const cacheFilePath = path.join(
        process.cwd(),
        "scripts",
        "cache",
        "places",
        "sri-lanka-places-enriched.json"
    );
    const forceCompact = process.argv.includes("--from-compact");

    let places: EnrichedPlace[];
    let sourceUsed: string;
    if (!forceCompact && fs.existsSync(cacheFilePath)) {
        places = JSON.parse(fs.readFileSync(cacheFilePath, "utf8")) as EnrichedPlace[];
        sourceUsed = "scripts/cache/places/sri-lanka-places-enriched.json";
    } else {
        places = getAllLocalPlacesForImport() as EnrichedPlace[];
        sourceUsed = "src/data/places-compact.json.gz";
    }

    if (places.length === 0) {
        console.error(
            "No places found in scripts/cache/places/sri-lanka-places-enriched.json or src/data/places-compact.json.gz."
        );
        process.exit(1);
    }

    if (!process.env.DATABASE_URL) {
        console.log(
            JSON.stringify(
                {
                    mode: "DRY_RUN_NO_DATABASE_URL",
                    sourceUsed,
                    placesReady: places.length,
                    indexableCount: places.filter((p) => p.indexable).length,
                    withSinhala: places.filter((p) => p.nameSi).length,
                    withTamil: places.filter((p) => p.nameTa).length,
                    sampleNearestCount: places[0]?.nearestOffices?.length ?? 0,
                },
                null,
                2
            )
        );
        return;
    }

    const prisma = new PrismaClient();
    try {
        const existingCount = await prisma.place.count();
        if (!apply) {
            console.log(
                JSON.stringify(
                    {
                        mode: "DRY_RUN",
                        existingInDb: existingCount,
                        totalEnriched: places.length,
                    },
                    null,
                    2
                )
            );
            return;
        }

        console.log(`Importing ${places.length} Sri Lanka places in fast bulk batches...`);
        const BATCH = 1000;
        const now = new Date();

        // Fast idempotent strategy: createMany(skipDuplicates) on fresh DB, or bulk jsonb ON CONFLICT DO UPDATE
        if (existingCount === 0) {
            for (let i = 0; i < places.length; i += BATCH) {
                const chunk = places.slice(i, i + BATCH);
                await prisma.place.createMany({
                    data: chunk.map((p) => ({
                        id: deterministicId(p.slug),
                        slug: p.slug,
                        name: p.name,
                        nameSi: p.nameSi,
                        nameTa: p.nameTa,
                        altNames: p.altNames ?? [],
                        placeType: p.placeType,
                        gnCode: p.gnCode,
                        dsDivision: p.dsDivision,
                        district: p.district,
                        province: p.province,
                        latitude: p.latitude,
                        longitude: p.longitude,
                        coordPrecision: p.coordPrecision,
                        population: p.population,
                        indexable: p.indexable,
                        phoneticStrict: p.phoneticStrict,
                        phoneticLoose: p.phoneticLoose,
                        nearestOffices: JSON.parse(JSON.stringify(p.nearestOffices)),
                        createdAt: now,
                        updatedAt: now,
                    })),
                    skipDuplicates: true,
                });
                if ((i + BATCH) % 10000 === 0 || i + BATCH >= places.length) {
                    console.log(`  Inserted ${Math.min(i + BATCH, places.length)} / ${places.length}`);
                }
            }
        } else {
            const UPSERT_BATCH = 500;
            for (let i = 0; i < places.length; i += UPSERT_BATCH) {
                const chunk = places.slice(i, i + UPSERT_BATCH);
                const payload = JSON.stringify(
                    chunk.map((p) => ({
                        id: deterministicId(p.slug),
                        slug: p.slug,
                        name: p.name,
                        nameSi: p.nameSi,
                        nameTa: p.nameTa,
                        altNames: p.altNames ?? [],
                        placeType: p.placeType,
                        gnCode: p.gnCode,
                        dsDivision: p.dsDivision,
                        district: p.district,
                        province: p.province,
                        latitude: p.latitude,
                        longitude: p.longitude,
                        coordPrecision: p.coordPrecision,
                        population: p.population,
                        indexable: p.indexable,
                        phoneticStrict: p.phoneticStrict,
                        phoneticLoose: p.phoneticLoose,
                        nearestOffices: p.nearestOffices,
                    }))
                );
                await prisma.$executeRawUnsafe(
                    `
                    INSERT INTO "Place" (
                        "id", "slug", "name", "nameSi", "nameTa", "altNames",
                        "placeType", "gnCode", "dsDivision", "district", "province",
                        "latitude", "longitude", "coordPrecision", "population",
                        "indexable", "phoneticStrict", "phoneticLoose", "nearestOffices",
                        "createdAt", "updatedAt"
                    )
                    SELECT
                        v."id", v."slug", v."name", v."nameSi", v."nameTa",
                        COALESCE(ARRAY(SELECT jsonb_array_elements_text(v."altNames")), ARRAY[]::TEXT[]),
                        v."placeType", v."gnCode", v."dsDivision", v."district", v."province",
                        v."latitude", v."longitude", v."coordPrecision", v."population",
                        v."indexable", v."phoneticStrict", v."phoneticLoose", v."nearestOffices",
                        NOW(), NOW()
                    FROM jsonb_to_recordset($1::jsonb) AS v(
                        "id" TEXT,
                        "slug" TEXT,
                        "name" TEXT,
                        "nameSi" TEXT,
                        "nameTa" TEXT,
                        "altNames" JSONB,
                        "placeType" TEXT,
                        "gnCode" TEXT,
                        "dsDivision" TEXT,
                        "district" TEXT,
                        "province" TEXT,
                        "latitude" DOUBLE PRECISION,
                        "longitude" DOUBLE PRECISION,
                        "coordPrecision" TEXT,
                        "population" INTEGER,
                        "indexable" BOOLEAN,
                        "phoneticStrict" TEXT,
                        "phoneticLoose" TEXT,
                        "nearestOffices" JSONB
                    )
                    ON CONFLICT ("slug") DO UPDATE SET
                        "name" = EXCLUDED."name",
                        "nameSi" = EXCLUDED."nameSi",
                        "nameTa" = EXCLUDED."nameTa",
                        "altNames" = EXCLUDED."altNames",
                        "placeType" = EXCLUDED."placeType",
                        "gnCode" = EXCLUDED."gnCode",
                        "dsDivision" = EXCLUDED."dsDivision",
                        "district" = EXCLUDED."district",
                        "province" = EXCLUDED."province",
                        "latitude" = EXCLUDED."latitude",
                        "longitude" = EXCLUDED."longitude",
                        "coordPrecision" = EXCLUDED."coordPrecision",
                        "population" = EXCLUDED."population",
                        "indexable" = EXCLUDED."indexable",
                        "phoneticStrict" = EXCLUDED."phoneticStrict",
                        "phoneticLoose" = EXCLUDED."phoneticLoose",
                        "nearestOffices" = EXCLUDED."nearestOffices",
                        "updatedAt" = NOW()
                    `,
                    payload
                );
                if ((i + UPSERT_BATCH) % 10000 === 0 || i + UPSERT_BATCH >= places.length) {
                    console.log(`  Upserted ${Math.min(i + UPSERT_BATCH, places.length)} / ${places.length}`);
                }
            }
        }

        console.log("Places import completed successfully.");
    } finally {
        await prisma.$disconnect();
    }
}

main().catch((err) => {
    console.error("Places import failed:", err);
    process.exit(1);
});
