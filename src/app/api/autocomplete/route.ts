import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { autocompleteLocalOffices } from "@/lib/local-sqlite";
import { escapeSqlLike } from "@/lib/security";
import { normalizePostalCode } from "@/lib/site";
import {
    buildSearchableOfficeMeta,
    compareRankedOfficeResults,
    generateSqlSearchVariants,
    prepareOfficeQuery,
    scoreOfficeMatch,
    type RankedOfficeResult,
} from "@/lib/office-search";
import { Prisma } from "@prisma/client";
import { NextRequest, NextResponse } from "next/server";

export async function GET(request: NextRequest) {
    const searchParams = request.nextUrl.searchParams;
    const q = (searchParams.get("q")?.trim() || "").slice(0, 100);
    const mode = searchParams.get("mode") || "name"; // "name" | "division"

    // If no query string, simply return empty to avoid full table scans
    if (!q || q.length === 0) {
        return NextResponse.json(
            { suggestions: [] },
            {
                status: 200,
                headers: {
                    "Cache-Control": "public, s-maxage=86400, stale-while-revalidate=86400",
                },
            }
        );
    }

    if (!hasDatabaseUrl) {
        return NextResponse.json(
            { suggestions: autocompleteLocalOffices(q, mode) },
            {
                status: 200,
                headers: {
                    "Cache-Control": "public, max-age=3600, s-maxage=86400, stale-while-revalidate=86400",
                },
            }
        );
    }

    try {
        let suggestions: string[] = [];
        const pq = prepareOfficeQuery(q);
        const sqlVariants = generateSqlSearchVariants(q);
        const activeVariants = sqlVariants.length > 0 ? sqlVariants : [pq.cleanedTerm || q];

        if (mode === "name" || mode === "all") {
            const isNumeric = pq.isNumeric;
            const primary = pq.cleanedTerm || q;
            const strippedDigits = isNumeric ? primary.replace(/^0+/, "") || primary : primary;
            const escapedPrefix = escapeSqlLike(primary) + "%";

            const variantConditions: Prisma.Sql[] = [
                Prisma.sql`"postalCode" ILIKE ${escapedPrefix} ESCAPE '\\'`,
                Prisma.sql`("postalCode" ~ '^[0-9]+$' AND LPAD("postalCode", 5, '0') ILIKE ${escapedPrefix} ESCAPE '\\')`,
                Prisma.sql`"postalCode" = ${strippedDigits}`,
            ];
            for (const variant of activeVariants) {
                const escapedVar = escapeSqlLike(variant);
                if (/^\d{5}$/.test(variant)) {
                    const strippedVar = variant.replace(/^0+/, "") || variant;
                    variantConditions.push(
                        Prisma.sql`("postalCode" ~ '^[0-9]+$' AND LPAD("postalCode", 5, '0') = ${variant})`,
                        Prisma.sql`"postalCode" = ${strippedVar}`
                    );
                } else {
                    variantConditions.push(
                        Prisma.sql`name ILIKE ${escapedVar + "%"} ESCAPE '\\'`,
                        Prisma.sql`name ILIKE ${"%" + escapedVar + "%"} ESCAPE '\\'`,
                        Prisma.sql`similarity(name, ${variant}) > 0.18`
                    );
                }
            }

            const variantSimExpr = Prisma.join(
                activeVariants.map((v) => Prisma.sql`similarity(name, ${v})`),
                ", "
            );
            const whereClause = Prisma.join(variantConditions, " OR ");

            // Fetch top 25 candidate offices across phonetic/alias variants and rank with Sri Lankan phonetic scorer
            const offices = await prisma.$queryRaw<{ id: string; slug: string; name: string; postalCode: string }[]>`
                SELECT id, slug, name, "postalCode" FROM (
                    SELECT DISTINCT id, slug, name, "postalCode", GREATEST(${variantSimExpr}) as sim
                    FROM "PostOffice"
                    WHERE ${whereClause}
                ) as subquery
                ORDER BY sim DESC, name ASC
                LIMIT 25;
            `;

            const scored: RankedOfficeResult<{ name: string; postalCode: string }>[] = [];
            for (const o of offices) {
                const meta = buildSearchableOfficeMeta({
                    id: o.id,
                    slug: o.slug,
                    name: o.name,
                    postalCode: o.postalCode,
                });
                const m = scoreOfficeMatch(meta, pq, mode === "all" ? "all" : "name");
                scored.push({
                    item: o,
                    meta,
                    score: m?.score ?? 200,
                    matchKind: m?.matchKind ?? "fuzzy",
                    isCorrection: m?.isCorrection ?? true,
                });
            }
            scored.sort(compareRankedOfficeResults);

            const seenLabels = new Set<string>();
            for (const entry of scored) {
                const code = normalizePostalCode(entry.item.postalCode);
                const label = isNumeric && code ? `${entry.item.name} (${code})` : entry.item.name;
                if (!seenLabels.has(label)) {
                    seenLabels.add(label);
                    suggestions.push(label);
                    if (suggestions.length >= 5) break;
                }
            }

            if (mode === "all" && suggestions.length < 5) {
                const fields = await prisma.postOfficeField.findMany({
                    where: {
                        name: "Division",
                        OR: activeVariants.map((v) => ({
                            value: {
                                startsWith: v,
                                mode: "insensitive" as const,
                            },
                        })),
                    },
                    distinct: ["value"],
                    take: 5 - suggestions.length,
                    select: {
                        value: true,
                    },
                    orderBy: {
                        value: "asc",
                    },
                });
                for (const f of fields) {
                    if (!suggestions.includes(f.value)) {
                        suggestions.push(f.value);
                    }
                }
            }
        } else if (mode === "division") {
            // Find distinct area names (Division fields) across phonetic variants
            const fields = await prisma.postOfficeField.findMany({
                where: {
                    name: "Division",
                    OR: activeVariants.map((v) => ({
                        value: {
                            contains: v,
                            mode: "insensitive" as const,
                        },
                    })),
                },
                distinct: ["value"],
                take: 10,
                select: {
                    value: true,
                },
                orderBy: {
                    value: "asc",
                },
            });
            suggestions = fields.map((f) => f.value).slice(0, 5);
        }

        return NextResponse.json(
            { suggestions },
            {
                status: 200,
                headers: {
                    // Cache generously for 24 hours at the Edge (CDN) level
                    // so repeated keystrokes from any user resolve instantly and save DB hits.
                    "Cache-Control": "public, max-age=3600, s-maxage=86400, stale-while-revalidate=86400",
                },
            }
        );
    } catch {
        return NextResponse.json(
            { suggestions: autocompleteLocalOffices(q, mode) },
            {
                status: 200,
                headers: {
                    "Cache-Control": "public, s-maxage=3600, stale-while-revalidate=86400",
                },
            }
        );
    }
}
