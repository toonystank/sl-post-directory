/**
 * Safe, fast, idempotent PostgreSQL enrichment importer.
 * Reads `post-office-enriched-2026-11-26.json` (or falls back to git-tracked
 * `src/data/offices-enriched.json`) and updates/inserts offices + fields in bulk
 * without disturbing existing Review, CommunityPhoto, EditRequest, or User relations,
 * and without overwriting existing `ADMIN_VERIFIED` coordinates.
 *
 * Run dry-run: npx tsx scripts/apply-postal-enrichment.ts
 * Apply to DB: npx tsx scripts/apply-postal-enrichment.ts --apply
 * Coords only: npx tsx scripts/apply-postal-enrichment.ts --apply --coords-only
 */
import * as fs from "fs";
import * as path from "path";
import { PrismaClient } from "@prisma/client";

interface EnrichedOffice {
    id: string;
    slug: string;
    name: string;
    postalCode: string;
    latitude: number | null;
    longitude: number | null;
    coordPrecision?: string | null;
    operatingHours: string | null;
    services?: string[];
    controllingOfficeId?: string | null;
    rmsc: string | null;
    fields: { name: string; value: string; type?: string }[];
}

const apply = process.argv.includes("--apply");
const coordsOnly = process.argv.includes("--coords-only");

async function main() {
    const primaryPath = path.join(process.cwd(), "post-office-enriched-2026-11-26.json");
    const fallbackPath = path.join(process.cwd(), "src", "data", "offices-enriched.json");
    const filePath = fs.existsSync(primaryPath) ? primaryPath : fallbackPath;
    if (!fs.existsSync(filePath)) {
        console.error(
            "Missing both post-office-enriched-2026-11-26.json and src/data/offices-enriched.json."
        );
        process.exit(1);
    }

    const offices = JSON.parse(fs.readFileSync(filePath, "utf8")) as EnrichedOffice[];

    if (!process.env.DATABASE_URL) {
        console.log(
            JSON.stringify(
                {
                    mode: "DRY_RUN_NO_DATABASE_URL",
                    sourceUsed: path.relative(process.cwd(), filePath),
                    recordsReady: offices.length,
                    withCoords: offices.filter((o) => o.latitude != null && o.longitude != null).length,
                    withControllingOffice: offices.filter((o) => o.controllingOfficeId).length,
                    withOperatingHours: offices.filter((o) => o.operatingHours).length,
                    withRmsc: offices.filter((o) => o.rmsc).length,
                },
                null,
                2
            )
        );
        return;
    }

    const prisma = new PrismaClient();
    try {
        const existing = await prisma.postOffice.findMany({
            select: {
                id: true,
                slug: true,
                latitude: true,
                longitude: true,
                coordPrecision: true,
                services: true,
            },
        });
        const existingById = new Map(existing.map((e) => [e.id, e]));
        const existingBySlug = new Map(existing.map((e) => [e.slug, e]));

        let toUpdate = 0;
        let toCreate = 0;
        let adminVerifiedPreserved = 0;
        for (const o of offices) {
            const match = existingById.get(o.id) ?? existingBySlug.get(o.slug);
            if (match) {
                toUpdate++;
                if (match.coordPrecision === "ADMIN_VERIFIED") adminVerifiedPreserved++;
            } else {
                toCreate++;
            }
        }

        if (!apply) {
            console.log(
                JSON.stringify(
                    {
                        mode: "DRY_RUN",
                        sourceUsed: path.relative(process.cwd(), filePath),
                        existingInDb: existing.length,
                        totalEnriched: offices.length,
                        toUpdate,
                        toCreate,
                        adminVerifiedPreserved,
                    },
                    null,
                    2
                )
            );
            return;
        }

        const resolvedIdMap = new Map<string, string>();
        const rowsToUpsert: Array<{
            targetId: string;
            slug: string;
            name: string;
            postalCode: string;
            latitude: number | null;
            longitude: number | null;
            coordPrecision: string | null;
            operatingHours: string | null;
            rmsc: string | null;
            services: string[];
            isExisting: boolean;
            fields: { name: string; value: string; type?: string }[];
        }> = [];

        for (const o of offices) {
            const match = existingById.get(o.id) ?? existingBySlug.get(o.slug);
            const targetId = match ? match.id : o.id;
            resolvedIdMap.set(o.id, targetId);

            // Never overwrite an admin-verified manual pin
            const preserveCoords =
                match?.coordPrecision === "ADMIN_VERIFIED" &&
                match.latitude != null &&
                match.longitude != null;

            rowsToUpsert.push({
                targetId,
                slug: match ? match.slug : o.slug,
                name: o.name,
                postalCode: o.postalCode ?? "",
                latitude: preserveCoords ? match.latitude : o.latitude,
                longitude: preserveCoords ? match.longitude : o.longitude,
                coordPrecision: preserveCoords ? "ADMIN_VERIFIED" : (o.coordPrecision ?? null),
                operatingHours: o.operatingHours ?? null,
                rmsc: o.rmsc ?? null,
                services: Array.isArray(o.services) && o.services.length > 0
                    ? o.services
                    : (match?.services ?? []),
                isExisting: Boolean(match),
                fields: o.fields ?? [],
            });
        }

        console.log(
            `Pass 1/3: Bulk upserting ${rowsToUpsert.length} offices (${toUpdate} update, ${toCreate} create, ${adminVerifiedPreserved} admin pins preserved)...`
        );
        const UPSERT_BATCH = 250;
        for (let i = 0; i < rowsToUpsert.length; i += UPSERT_BATCH) {
            const chunk = rowsToUpsert.slice(i, i + UPSERT_BATCH);
            const payload = JSON.stringify(
                chunk.map((r) => ({
                    id: r.targetId,
                    slug: r.slug,
                    name: r.name,
                    postalCode: r.postalCode,
                    latitude: r.latitude,
                    longitude: r.longitude,
                    coordPrecision: r.coordPrecision,
                    operatingHours: r.operatingHours,
                    rmsc: r.rmsc,
                    services: r.services,
                }))
            );

            if (coordsOnly) {
                await prisma.$executeRawUnsafe(
                    `
                    UPDATE "PostOffice" AS po
                    SET
                        "latitude" = v."latitude",
                        "longitude" = v."longitude",
                        "coordPrecision" = v."coordPrecision",
                        "updatedAt" = NOW()
                    FROM jsonb_to_recordset($1::jsonb) AS v(
                        "id" TEXT,
                        "latitude" DOUBLE PRECISION,
                        "longitude" DOUBLE PRECISION,
                        "coordPrecision" TEXT
                    )
                    WHERE po."id" = v."id"
                    `,
                    payload
                );
            } else {
                await prisma.$executeRawUnsafe(
                    `
                    INSERT INTO "PostOffice" (
                        "id", "slug", "name", "postalCode",
                        "latitude", "longitude", "coordPrecision",
                        "operatingHours", "rmsc", "services",
                        "createdAt", "updatedAt"
                    )
                    SELECT
                        v."id", v."slug", v."name", v."postalCode",
                        v."latitude", v."longitude", v."coordPrecision",
                        v."operatingHours", v."rmsc",
                        COALESCE(ARRAY(SELECT jsonb_array_elements_text(v."services")), ARRAY[]::TEXT[]),
                        NOW(), NOW()
                    FROM jsonb_to_recordset($1::jsonb) AS v(
                        "id" TEXT,
                        "slug" TEXT,
                        "name" TEXT,
                        "postalCode" TEXT,
                        "latitude" DOUBLE PRECISION,
                        "longitude" DOUBLE PRECISION,
                        "coordPrecision" TEXT,
                        "operatingHours" TEXT,
                        "rmsc" TEXT,
                        "services" JSONB
                    )
                    ON CONFLICT ("id") DO UPDATE SET
                        "name" = EXCLUDED."name",
                        "postalCode" = EXCLUDED."postalCode",
                        "latitude" = EXCLUDED."latitude",
                        "longitude" = EXCLUDED."longitude",
                        "coordPrecision" = EXCLUDED."coordPrecision",
                        "operatingHours" = EXCLUDED."operatingHours",
                        "rmsc" = EXCLUDED."rmsc",
                        "services" = CASE
                            WHEN array_length(EXCLUDED."services", 1) IS NOT NULL THEN EXCLUDED."services"
                            ELSE "PostOffice"."services"
                        END,
                        "updatedAt" = NOW()
                    `,
                    payload
                );
            }
            if ((i + UPSERT_BATCH) % 1000 === 0 || i + UPSERT_BATCH >= rowsToUpsert.length) {
                console.log(
                    `  Pass 1 progress: ${Math.min(i + UPSERT_BATCH, rowsToUpsert.length)}/${rowsToUpsert.length}`
                );
            }
        }

        if (!coordsOnly) {
            console.log("Pass 2/3: Refreshing PostOfficeField metadata in bulk batches...");
            const FIELD_BATCH = 200;
            for (let i = 0; i < rowsToUpsert.length; i += FIELD_BATCH) {
                const chunk = rowsToUpsert.slice(i, i + FIELD_BATCH);
                const ids = chunk.map((r) => r.targetId);
                const fieldRows = chunk.flatMap((r) =>
                    r.fields.map((f) => ({
                        postOfficeId: r.targetId,
                        name: f.name,
                        value: f.value,
                        type: f.type || "TEXT",
                    }))
                );
                await prisma.$transaction(
                    async (tx) => {
                        await tx.postOfficeField.deleteMany({
                            where: { postOfficeId: { in: ids } },
                        });
                        if (fieldRows.length > 0) {
                            await tx.postOfficeField.createMany({ data: fieldRows });
                        }
                    },
                    { timeout: 60000, maxWait: 20000 }
                );
                if ((i + FIELD_BATCH) % 1000 === 0 || i + FIELD_BATCH >= rowsToUpsert.length) {
                    console.log(
                        `  Pass 2 progress: ${Math.min(i + FIELD_BATCH, rowsToUpsert.length)}/${rowsToUpsert.length}`
                    );
                }
            }

            console.log("Pass 3/3: Linking controllingOfficeId relations in bulk...");
            const linkPairs: Array<{ id: string; parentId: string }> = [];
            const validIds = new Set<string>([
                ...existingById.keys(),
                ...rowsToUpsert.map((r) => r.targetId),
            ]);
            for (const o of offices) {
                if (!o.controllingOfficeId) continue;
                const id = resolvedIdMap.get(o.id) || o.id;
                const parentId = resolvedIdMap.get(o.controllingOfficeId) || o.controllingOfficeId;
                if (id !== parentId && validIds.has(id) && validIds.has(parentId)) {
                    linkPairs.push({ id, parentId });
                }
            }
            const LINK_BATCH = 500;
            for (let i = 0; i < linkPairs.length; i += LINK_BATCH) {
                const chunk = linkPairs.slice(i, i + LINK_BATCH);
                await prisma.$executeRawUnsafe(
                    `
                    UPDATE "PostOffice" AS po
                    SET "controllingOfficeId" = v."parentId", "updatedAt" = NOW()
                    FROM jsonb_to_recordset($1::jsonb) AS v("id" TEXT, "parentId" TEXT)
                    WHERE po."id" = v."id"
                    `,
                    JSON.stringify(chunk)
                );
            }
            console.log(`  Linked ${linkPairs.length} controllingOfficeId relations.`);
        }

        console.log("Enrichment import completed successfully.");
    } finally {
        await prisma.$disconnect();
    }
}

main().catch((err) => {
    console.error("Enrichment import failed:", err);
    process.exit(1);
});
