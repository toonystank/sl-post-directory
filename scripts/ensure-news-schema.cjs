/* eslint-disable @typescript-eslint/no-require-imports */
const { PrismaClient } = require("@prisma/client");

const EXPECTED_COLUMNS = [
    "category",
    "contentHtmlSi",
    "contentHtmlTa",
    "coverCaption",
    "coverImage",
    "excerptSi",
    "excerptTa",
    "featured",
    "sourceUrl",
    "titleSi",
    "titleTa",
];

async function main() {
    const databaseUrl = process.env.DATABASE_URL && process.env.DATABASE_URL.trim();
    if (!databaseUrl) {
        console.log("[schema] DATABASE_URL not set — skipping BlogPost news columns check.");
        return;
    }

    const prisma = new PrismaClient();
    try {
        const tableCheck = await prisma.$queryRawUnsafe(
            'SELECT to_regclass(\'"BlogPost"\')::text AS tbl'
        );
        if (!Array.isArray(tableCheck) || !tableCheck[0] || !tableCheck[0].tbl) {
            console.log("[schema] BlogPost table not found — skipping BlogPost news columns check.");
            return;
        }

        await prisma.$executeRawUnsafe(`
            ALTER TABLE "BlogPost"
              ADD COLUMN IF NOT EXISTS "category" TEXT NOT NULL DEFAULT 'GUIDE',
              ADD COLUMN IF NOT EXISTS "coverImage" TEXT,
              ADD COLUMN IF NOT EXISTS "coverCaption" TEXT,
              ADD COLUMN IF NOT EXISTS "featured" BOOLEAN NOT NULL DEFAULT false,
              ADD COLUMN IF NOT EXISTS "sourceUrl" TEXT,
              ADD COLUMN IF NOT EXISTS "titleSi" TEXT,
              ADD COLUMN IF NOT EXISTS "excerptSi" TEXT,
              ADD COLUMN IF NOT EXISTS "contentHtmlSi" TEXT,
              ADD COLUMN IF NOT EXISTS "titleTa" TEXT,
              ADD COLUMN IF NOT EXISTS "excerptTa" TEXT,
              ADD COLUMN IF NOT EXISTS "contentHtmlTa" TEXT
        `);

        await prisma.$executeRawUnsafe(`
            CREATE INDEX IF NOT EXISTS "BlogPost_published_category_date_idx"
              ON "BlogPost"("published", "category", "date")
        `);

        const cols = await prisma.$queryRawUnsafe(`
            SELECT column_name
            FROM information_schema.columns
            WHERE table_schema = current_schema()
              AND table_name = 'BlogPost'
              AND column_name IN (
                'category',
                'contentHtmlSi',
                'contentHtmlTa',
                'coverCaption',
                'coverImage',
                'excerptSi',
                'excerptTa',
                'featured',
                'sourceUrl',
                'titleSi',
                'titleTa'
              )
            ORDER BY column_name
        `);

        const found = Array.isArray(cols) ? cols.map((row) => row.column_name) : [];
        if (found.length < EXPECTED_COLUMNS.length) {
            throw new Error(
                `Expected columns [${EXPECTED_COLUMNS.join(", ")}], found [${found.join(", ")}]`
            );
        }

        console.log(`[schema] Verified BlogPost news columns: ${found.join(", ")}`);

        // Ensure Mail Routing Beta feature flag columns exist on User & SiteSettings
        const userTableCheck = await prisma.$queryRawUnsafe(
            'SELECT to_regclass(\'"User"\')::text AS tbl'
        );
        if (Array.isArray(userTableCheck) && userTableCheck[0] && userTableCheck[0].tbl) {
            await prisma.$executeRawUnsafe(`
                ALTER TABLE "User"
                  ADD COLUMN IF NOT EXISTS "mailRoutingBetaEnabled" BOOLEAN NOT NULL DEFAULT false
            `);
            console.log('[schema] Verified User.mailRoutingBetaEnabled column.');
        }

        const settingsTableCheck = await prisma.$queryRawUnsafe(
            'SELECT to_regclass(\'"SiteSettings"\')::text AS tbl'
        );
        if (Array.isArray(settingsTableCheck) && settingsTableCheck[0] && settingsTableCheck[0].tbl) {
            await prisma.$executeRawUnsafe(`
                ALTER TABLE "SiteSettings"
                  ADD COLUMN IF NOT EXISTS "mailRoutingBetaAvailable" BOOLEAN NOT NULL DEFAULT true,
                  ADD COLUMN IF NOT EXISTS "mailRoutingSelfOptIn" BOOLEAN NOT NULL DEFAULT true
            `);
            console.log('[schema] Verified SiteSettings mail routing beta columns.');
        }

        // Ensure PostOffice.coordPrecision and Place table exist for All-Villages & Nearest Office feature
        const poTableCheck = await prisma.$queryRawUnsafe(
            'SELECT to_regclass(\'"PostOffice"\')::text AS tbl'
        );
        if (Array.isArray(poTableCheck) && poTableCheck[0] && poTableCheck[0].tbl) {
            await prisma.$executeRawUnsafe(`
                ALTER TABLE "PostOffice"
                  ADD COLUMN IF NOT EXISTS "coordPrecision" TEXT
            `);
            await prisma.$executeRawUnsafe(`
                CREATE INDEX IF NOT EXISTS "PostOffice_latitude_longitude_idx"
                  ON "PostOffice"("latitude", "longitude")
            `);
            console.log('[schema] Verified PostOffice.coordPrecision and spatial index.');
        }

        await prisma.$executeRawUnsafe(`CREATE EXTENSION IF NOT EXISTS pg_trgm`);
        await prisma.$executeRawUnsafe(`
            CREATE TABLE IF NOT EXISTS "Place" (
                "id" TEXT NOT NULL,
                "slug" TEXT NOT NULL,
                "name" TEXT NOT NULL,
                "nameSi" TEXT,
                "nameTa" TEXT,
                "altNames" TEXT[] DEFAULT ARRAY[]::TEXT[],
                "placeType" TEXT NOT NULL,
                "gnCode" TEXT,
                "dsDivision" TEXT NOT NULL,
                "district" TEXT NOT NULL,
                "province" TEXT NOT NULL,
                "latitude" DOUBLE PRECISION NOT NULL,
                "longitude" DOUBLE PRECISION NOT NULL,
                "coordPrecision" TEXT NOT NULL,
                "population" INTEGER NOT NULL DEFAULT 0,
                "indexable" BOOLEAN NOT NULL DEFAULT false,
                "phoneticStrict" TEXT NOT NULL,
                "phoneticLoose" TEXT NOT NULL,
                "nearestOffices" JSONB NOT NULL,
                "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
                "updatedAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
                CONSTRAINT "Place_pkey" PRIMARY KEY ("id")
            )
        `);
        await prisma.$executeRawUnsafe(`CREATE UNIQUE INDEX IF NOT EXISTS "Place_slug_key" ON "Place"("slug")`);
        await prisma.$executeRawUnsafe(`CREATE INDEX IF NOT EXISTS "Place_district_idx" ON "Place"("district")`);
        await prisma.$executeRawUnsafe(`CREATE INDEX IF NOT EXISTS "Place_dsDivision_idx" ON "Place"("dsDivision")`);
        await prisma.$executeRawUnsafe(`CREATE INDEX IF NOT EXISTS "Place_indexable_idx" ON "Place"("indexable")`);
        await prisma.$executeRawUnsafe(`CREATE INDEX IF NOT EXISTS "Place_phoneticStrict_idx" ON "Place"("phoneticStrict")`);
        await prisma.$executeRawUnsafe(`CREATE INDEX IF NOT EXISTS "Place_phoneticLoose_idx" ON "Place"("phoneticLoose")`);
        await prisma.$executeRawUnsafe(`CREATE INDEX IF NOT EXISTS "Place_latitude_longitude_idx" ON "Place"("latitude", "longitude")`);
        await prisma.$executeRawUnsafe(`CREATE INDEX IF NOT EXISTS "Place_name_trgm_idx" ON "Place" USING GIN ("name" gin_trgm_ops)`);
        await prisma.$executeRawUnsafe(`CREATE INDEX IF NOT EXISTS "Place_nameSi_trgm_idx" ON "Place" USING GIN ("nameSi" gin_trgm_ops)`);
        await prisma.$executeRawUnsafe(`CREATE INDEX IF NOT EXISTS "Place_nameTa_trgm_idx" ON "Place" USING GIN ("nameTa" gin_trgm_ops)`);
        await prisma.$executeRawUnsafe(`CREATE INDEX IF NOT EXISTS "Place_phoneticStrict_trgm_idx" ON "Place" USING GIN ("phoneticStrict" gin_trgm_ops)`);
        console.log('[schema] Verified Place table and trigram/spatial indexes.');
    } finally {
        await prisma.$disconnect();
    }
}

main().catch((err) => {
    const message = err instanceof Error ? err.message : String(err);
    console.error("[schema] Failed to ensure BlogPost news columns:", message);
    process.exit(1);
});
