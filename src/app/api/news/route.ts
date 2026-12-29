import { NextRequest, NextResponse } from "next/server";
import {
    extractSourceDomain,
    getAllPosts,
    normalizeBlogCategory,
    resolveLocalizedBlogPost,
} from "@/lib/blog";
import { getVariablesMap, replacePlaceholders } from "@/lib/variables";

const NEWS_CACHE_CONTROL =
    "public, max-age=120, s-maxage=600, stale-while-revalidate=3600";

export async function GET(request: NextRequest) {
    try {
        const localeParam = request.nextUrl.searchParams.get("locale") || "en";
        const locale = localeParam === "si" || localeParam === "ta" ? localeParam : "en";
        const includeBody = request.nextUrl.searchParams.get("full") !== "0";

        const [posts, variables] = await Promise.all([getAllPosts(), getVariablesMap()]);

        const items = posts.map((post) => {
            const localized = resolveLocalizedBlogPost(post, locale);
            const interpolatedHtml = includeBody
                ? replacePlaceholders(localized.contentHtml, variables)
                : "";
            const dateIso =
                post.date instanceof Date
                    ? post.date.toISOString().slice(0, 10)
                    : String(post.date || "").slice(0, 10);

            return {
                id: post.id,
                slug: post.slug,
                title: replacePlaceholders(localized.title, variables),
                excerpt: replacePlaceholders(localized.excerpt, variables),
                contentHtml: interpolatedHtml,
                date: dateIso,
                author: post.author || "Lanka Post Editorial",
                readingTime: localized.readingTime,
                category: normalizeBlogCategory(post.category),
                tags: Array.isArray(post.tags) ? post.tags : [],
                featured: Boolean(post.featured),
                coverImage: post.coverImage || null,
                coverCaption: post.coverCaption || null,
                sourceUrl: post.sourceUrl || null,
                sourceDomain: extractSourceDomain(post.sourceUrl),
                activeLocale: localized.activeLocale,
                availableLocales: localized.availableLocales,
            };
        });

        return NextResponse.json(
            { articles: items, total: items.length, locale },
            { status: 200, headers: { "Cache-Control": NEWS_CACHE_CONTROL } }
        );
    } catch (error) {
        console.error("Public News API Error:", error);
        return NextResponse.json(
            { error: "Failed to load postal news" },
            { status: 500, headers: { "Cache-Control": "no-store" } }
        );
    }
}
