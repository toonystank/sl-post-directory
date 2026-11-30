import type { Metadata } from "next";
import { setRequestLocale } from "next-intl/server";
import HomeHero from "@/components/directory/HomeHero";
import HomeBottomSection, {
    type DivisionLink,
    type HomeNewsItem,
} from "@/components/directory/HomeBottomSection";
import NewsTickerBar from "@/components/news/NewsTickerBar";
import BlogCard from "@/components/BlogCard";
import {
    extractSourceDomain,
    getActiveBreakingAlerts,
    getLatestPosts,
    resolveLocalizedBlogPost,
} from "@/lib/blog";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { loadLocalOffices } from "@/lib/local-sqlite";
import { safeJsonLd } from "@/lib/security";
import {
    buildLocalizedAlternates,
    buildLocalizedUrl,
    getDefaultOpenGraphImages,
    getOgLocale,
    getSiteUrl,
    normalizePostalCode,
    slugifyDivision,
} from "@/lib/site";

export const revalidate = 3600;

export async function generateMetadata({
    params,
}: {
    params: Promise<{ locale: string }>;
}): Promise<Metadata> {
    const { locale } = await params;
    return {
        alternates: buildLocalizedAlternates("/", locale),
        openGraph: {
            url: buildLocalizedUrl("/", locale),
            locale: getOgLocale(locale),
            images: getDefaultOpenGraphImages(),
        },
    };
}

interface RawDivisionInfo {
    name: string;
    count?: number;
    prefix?: string;
}

function buildDivisionLinks(items: RawDivisionInfo[]): DivisionLink[] {
    const map = new Map<string, DivisionLink>();
    for (const item of items) {
        const name = item.name.trim();
        const slug = slugifyDivision(name);
        if (!name || !slug) continue;
        const existing = map.get(slug);
        if (existing) {
            existing.count = (existing.count ?? 0) + (item.count ?? 0) || existing.count;
            if (!existing.prefix && item.prefix) existing.prefix = item.prefix;
        } else {
            map.set(slug, {
                name,
                slug,
                count: item.count,
                prefix: item.prefix,
            });
        }
    }
    return Array.from(map.values()).sort((a, b) => a.name.localeCompare(b.name));
}

async function getHomeDirectoryStats(): Promise<{
    totalOffices: number;
    divisions: DivisionLink[];
}> {
    const fallbackFromLocal = () => {
        const local = loadLocalOffices();
        const counts = new Map<string, { name: string; count: number; prefix?: string }>();
        for (const o of local) {
            const divName = o.fields.find((f) => f.name === "Division")?.value?.trim();
            if (!divName) continue;
            const code = normalizePostalCode(o.postalCode);
            const prefix = /^\d{5}$/.test(code) ? code.slice(0, 2) : undefined;
            const existing = counts.get(divName);
            if (existing) {
                existing.count += 1;
                if (!existing.prefix && prefix) existing.prefix = prefix;
            } else {
                counts.set(divName, { name: divName, count: 1, prefix });
            }
        }
        return {
            totalOffices: local.length || 4036,
            divisions: buildDivisionLinks(Array.from(counts.values())),
        };
    };

    if (!hasDatabaseUrl) {
        return fallbackFromLocal();
    }
    try {
        const [count, divGroups] = await Promise.all([
            prisma.postOffice.count(),
            prisma.postOfficeField.groupBy({
                by: ["value"],
                where: { name: "Division" },
                _count: { value: true },
            }),
        ]);
        const divisions = buildDivisionLinks(
            divGroups.map((d) => ({
                name: d.value,
                count: d._count.value,
            }))
        );
        if (count > 0 && divisions.length > 0) {
            return { totalOffices: count, divisions };
        }
        return fallbackFromLocal();
    } catch {
        return fallbackFromLocal();
    }
}

export default async function Home({
    params,
}: {
    params: Promise<{ locale: string }>;
}) {
    const { locale } = await params;
    setRequestLocale(locale);
    const [posts, breakingAlerts, { totalOffices, divisions }] = await Promise.all([
        getLatestPosts(6),
        getActiveBreakingAlerts(4),
        getHomeDirectoryStats(),
    ]);

    const serializePost = (post: (typeof posts)[number]): HomeNewsItem => {
        const localized = resolveLocalizedBlogPost(post, locale);
        return {
            slug: post.slug,
            title: localized.title,
            excerpt: localized.excerpt,
            date: post.date.toISOString(),
            readingTime: localized.readingTime,
            tags: post.tags,
            category: post.category || "GUIDE",
            coverImage: post.coverImage ?? null,
            featured: Boolean(post.featured),
            sourceDomain: extractSourceDomain(post.sourceUrl),
            availableLocales: localized.availableLocales,
            breakingUntil: post.breakingUntil ? post.breakingUntil.toISOString() : null,
        };
    };

    const serializedLatest = posts.map(serializePost);
    const serializedBreaking = breakingAlerts.map(serializePost);
    const mobileGuidePosts = serializedLatest.slice(0, 3);

    const siteUrl = getSiteUrl();
    const jsonLd = {
        "@context": "https://schema.org",
        "@type": "WebSite",
        name: "Lanka Post",
        url: buildLocalizedUrl("/", locale),
        potentialAction: {
            "@type": "SearchAction",
            target: `${siteUrl}/browse?q={search_term_string}`,
            "query-input": "required name=search_term_string",
        },
    };

    return (
        <div className="flex flex-col min-h-screen bg-background overflow-x-clip">
            <script
                type="application/ld+json"
                dangerouslySetInnerHTML={{ __html: safeJsonLd(jsonLd) }}
            />
            <NewsTickerBar variant="home-breaking" items={serializedBreaking} />
            <div suppressHydrationWarning className="w-full bg-background relative z-20">
                <HomeHero total={totalOffices} divisionCount={divisions.length || 26} />
            </div>

            <HomeBottomSection
                divisions={divisions}
                breakingAlerts={serializedBreaking}
                latestPosts={serializedLatest}
            >
                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
                    {mobileGuidePosts.map((post) => (
                        <BlogCard
                            key={post.slug}
                            slug={post.slug}
                            title={post.title}
                            excerpt={post.excerpt}
                            date={post.date}
                            readingTime={post.readingTime}
                            tags={post.tags}
                            category={post.category}
                            coverImage={post.coverImage}
                            featured={post.featured}
                            sourceDomain={post.sourceDomain}
                            availableLocales={post.availableLocales}
                        />
                    ))}
                </div>
            </HomeBottomSection>
        </div>
    );
}
