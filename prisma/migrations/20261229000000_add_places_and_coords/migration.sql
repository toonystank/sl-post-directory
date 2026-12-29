-- Add coordPrecision and spatial index on PostOffice
ALTER TABLE "PostOffice" ADD COLUMN IF NOT EXISTS "coordPrecision" TEXT;
CREATE INDEX IF NOT EXISTS "PostOffice_latitude_longitude_idx" ON "PostOffice"("latitude", "longitude");

-- Ensure pg_trgm extension is available for fuzzy / substring search on Place names
CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- CreateTable Place (All Sri Lanka Villages, GN Divisions, DS Divisions, Towns & Estates)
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
    "updatedAt" TIMESTAMP(3) NOT NULL,

    CONSTRAINT "Place_pkey" PRIMARY KEY ("id")
);

CREATE UNIQUE INDEX IF NOT EXISTS "Place_slug_key" ON "Place"("slug");
CREATE INDEX IF NOT EXISTS "Place_district_idx" ON "Place"("district");
CREATE INDEX IF NOT EXISTS "Place_dsDivision_idx" ON "Place"("dsDivision");
CREATE INDEX IF NOT EXISTS "Place_indexable_idx" ON "Place"("indexable");
CREATE INDEX IF NOT EXISTS "Place_phoneticStrict_idx" ON "Place"("phoneticStrict");
CREATE INDEX IF NOT EXISTS "Place_phoneticLoose_idx" ON "Place"("phoneticLoose");
CREATE INDEX IF NOT EXISTS "Place_latitude_longitude_idx" ON "Place"("latitude", "longitude");

-- Trigram GIN indexes for instant fuzzy & trilingual search across 66k+ Sri Lanka places
CREATE INDEX IF NOT EXISTS "Place_name_trgm_idx" ON "Place" USING GIN ("name" gin_trgm_ops);
CREATE INDEX IF NOT EXISTS "Place_nameSi_trgm_idx" ON "Place" USING GIN ("nameSi" gin_trgm_ops);
CREATE INDEX IF NOT EXISTS "Place_nameTa_trgm_idx" ON "Place" USING GIN ("nameTa" gin_trgm_ops);
CREATE INDEX IF NOT EXISTS "Place_phoneticStrict_trgm_idx" ON "Place" USING GIN ("phoneticStrict" gin_trgm_ops);
