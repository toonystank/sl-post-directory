import { Suspense } from "react";
import type { Metadata } from "next";
import { setRequestLocale } from "next-intl/server";
import SearchDirectory from "@/components/SearchDirectory";
import type { InitialDirectoryData } from "@/components/directory/useDirectoryState";
import { Link } from "@/navigation";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { loadLocalOffices } from "@/lib/local-sqlite";
import { getLocalizedPageMetadata } from "@/lib/seo-office";
import {
    buildLocalizedAlternates,
    buildLocalizedUrl,
    getDefaultOpenGraphImages,
    getOgLocale,
    normalizePostalCode,
    slugifyDivision,
} from "@/lib/site";
import BrowseLoading from "./loading";

export const revalidate = 86400;

const INITIAL_SSR_LIMIT = 24;

export async function generateMetadata({
    params,
}: {
    params: Promise<{ locale: string }>;
}): Promise<Metadata> {
    const { locale } = await params;
    const { title, description } = getLocalizedPageMetadata("browse", locale);
    return {
        title,
        description,
        alternates: buildLocalizedAlternates("/browse", locale),
        openGraph: {
            title: `${title} | Lanka Post`,
            description,
            url: buildLocalizedUrl("/browse", locale),
            locale: getOgLocale(locale),
            images: getDefaultOpenGraphImages(`${title} | Lanka Post`),
        },
    };
}

async function getInitialBrowseData(): Promise<InitialDirectoryData> {
    const fromLocal = (): InitialDirectoryData => {
        const local = loadLocalOffices();
        const divSet = new Set<string>();
        for (const o of local) {
            const d = o.fields.find((f) => f.name === "Division")?.value?.trim();
            if (d) divSet.add(d);
        }
        const sorted = [...local].sort((a, b) => a.name.localeCompare(b.name));
        const slice = sorted.slice(0, INITIAL_SSR_LIMIT);
        return {
            offices: slice.map((o) => ({
                id: o.id,
                slug: o.slug,
                name: o.name,
                postalCode: normalizePostalCode(o.postalCode),
                operatingHours: o.operatingHours,
                rmsc: o.rmsc,
                services: o.services,
                fields: o.fields.map((f) => ({ name: f.name, value: f.value })),
                controllingOffice: o.controllingOffice
                    ? {
                          id: o.controllingOffice.id,
                          slug: o.controllingOffice.slug,
                          name: o.controllingOffice.name,
                          postalCode: normalizePostalCode(o.controllingOffice.postalCode),
                          shortCode: o.controllingOffice.shortCode,
                      }
                    : null,
                controlledOffices: o.controlledOffices?.map((c) => ({
                    id: c.id,
                    slug: c.slug,
                    name: c.name,
                    postalCode: normalizePostalCode(c.postalCode),
                    shortCode: c.shortCode,
                    delivery: c.delivery,
                })),
            })),
            total: sorted.length,
            nextCursor: sorted.length > INITIAL_SSR_LIMIT ? INITIAL_SSR_LIMIT : null,
            divisions: Array.from(divSet).sort((a, b) => a.localeCompare(b)),
        };
    };

    if (!hasDatabaseUrl) {
        return fromLocal();
    }

    try {
        const [rows, total, divRows] = await Promise.all([
            prisma.postOffice.findMany({
                take: INITIAL_SSR_LIMIT,
                orderBy: { name: "asc" },
                include: {
                    fields: { select: { name: true, value: true } },
                    controllingOffice: {
                        select: {
                            id: true,
                            slug: true,
                            name: true,
                            postalCode: true,
                            fields: { where: { name: "Short Code" }, select: { value: true } },
                        },
                    },
                    controlledOffices: {
                        orderBy: { name: "asc" },
                        select: { id: true, slug: true, name: true, postalCode: true },
                    },
                },
            }),
            prisma.postOffice.count(),
            prisma.postOfficeField.findMany({
                where: { name: "Division" },
                distinct: ["value"],
                select: { value: true },
            }),
        ]);

        if (rows.length === 0) return fromLocal();

        const divisions = Array.from(
            new Set(divRows.map((d) => d.value.trim()).filter(Boolean))
        ).sort((a, b) => a.localeCompare(b));

        return {
            offices: rows.map((o) => ({
                id: o.id,
                slug: o.slug,
                name: o.name,
                postalCode: normalizePostalCode(o.postalCode),
                operatingHours: o.operatingHours,
                rmsc: o.rmsc,
                services: o.services,
                fields: o.fields,
                controllingOffice: o.controllingOffice
                    ? {
                          id: o.controllingOffice.id,
                          slug: o.controllingOffice.slug,
                          name: o.controllingOffice.name,
                          postalCode: normalizePostalCode(o.controllingOffice.postalCode),
                          shortCode: o.controllingOffice.fields[0]?.value,
                      }
                    : null,
                controlledOffices: o.controlledOffices.map((c) => ({
                    id: c.id,
                    slug: c.slug,
                    name: c.name,
                    postalCode: normalizePostalCode(c.postalCode),
                })),
            })),
            total,
            nextCursor: total > INITIAL_SSR_LIMIT ? INITIAL_SSR_LIMIT : null,
            divisions,
        };
    } catch {
        return fromLocal();
    }
}

export default async function BrowsePage({
    params,
}: {
    params: Promise<{ locale: string }>;
}) {
    const { locale } = await params;
    setRequestLocale(locale);
    const initialData = await getInitialBrowseData();

    const divisionLinks = initialData.divisions
        .map((name) => ({ name, slug: slugifyDivision(name) }))
        .filter((d) => d.slug);

    return (
        <div className="flex flex-col min-h-screen bg-background">
            <Suspense fallback={<BrowseLoading />}>
                <div suppressHydrationWarning className="flex-1 w-full bg-background relative z-20">
                    <SearchDirectory initialData={initialData} />
                </div>
            </Suspense>

            {divisionLinks.length > 0 && (
                <section className="border-t border-border md:border-t-2 md:border-foreground/20 bg-card/40 py-6 md:py-8">
                    <div className="container mx-auto px-3 sm:px-4">
                        <h2 className="font-heading text-base sm:text-xl font-extrabold [font-stretch:82%] mb-3">
                            Browse Post Offices by Postal Division
                        </h2>
                        <div className="flex gap-2 overflow-x-auto scrollbar-hide snap-carousel pb-1 md:flex-wrap md:overflow-visible md:pb-0">
                            {divisionLinks.map((div) => (
                                <Link
                                    key={div.slug}
                                    href={`/district/${div.slug}`}
                                    className="tap shrink-0 whitespace-nowrap rounded-full border border-border md:border-[1.5px] md:border-foreground/45 bg-card px-3 py-1.5 text-xs font-semibold hover:border-foreground hover:bg-secondary/35 transition-colors"
                                >
                                    {div.name}
                                </Link>
                            ))}
                        </div>
                    </div>
                </section>
            )}
        </div>
    );
}
