import { NextRequest, NextResponse } from "next/server";
import {
    extractSourceDomain,
    getAllPosts,
    getPostBySlug,
    normalizeBlogCategory,
    resolveLocalizedBlogPost,
    selectRelatedPosts,
} from "@/lib/blog";
import { getVariablesMap, replacePlaceholders } from "@/lib/variables";

const NEWS_ITEM_CACHE_CONTROL =
    "public, max-age=120, s-maxage=600, stale-while-revalidate=3600";

export async function GET(
    request: NextRequest,
    { params }: { params: Promise<{ slug: string }> }
) {
    try {
        const { slug } = await params;
        const cleanSlug = slug?.trim();
        if (!cleanSlug || cleanSlug.length > 180) {
            return NextResponse.json({ error: "Invalid article slug" }, { status: 400 });
        }

        const localeParam = request.nextUrl.searchParams.get("locale") || "en";
        const locale = localeParam === "si" || localeParam === "ta" ? localeParam : "en";

        const [post, allPosts, variables] = await Promise.all([
            getPostBySlug(cleanSlug),
            getAllPosts(),
            getVariablesMap(),
        ]);

        if (!post) {
            return NextResponse.json({ error: "Article not found" }, { status: 404 });
        }

        const localized = resolveLocalizedBlogPost(post, locale);
        const related = selectRelatedPosts(allPosts, post, 3).map((rel) => {
            const relLoc = resolveLocalizedBlogPost(rel, locale);
            return {
                slug: rel.slug,
                title: replacePlaceholders(relLoc.title, variables),
                excerpt: replacePlaceholders(relLoc.excerpt, variables),
                date:
                    rel.date instanceof Date
                        ? rel.date.toISOString().slice(0, 10)
                        : String(rel.date || "").slice(0, 10),
                readingTime: relLoc.readingTime,
                category: normalizeBlogCategory(rel.category),
                coverImage: rel.coverImage || null,
            };
        });

        const dateIso =
            post.date instanceof Date
                ? post.date.toISOString().slice(0, 10)
                : String(post.date || "").slice(0, 10);

        return NextResponse.json(
            {
                article: {
                    id: post.id,
                    slug: post.slug,
                    title: replacePlaceholders(localized.title, variables),
                    excerpt: replacePlaceholders(localized.excerpt, variables),
                    contentHtml: replacePlaceholders(localized.contentHtml, variables),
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
                },
                related,
            },
            { status: 200, headers: { "Cache-Control": NEWS_ITEM_CACHE_CONTROL } }
        );
    } catch (error) {
        console.error("Public News Detail API Error:", error);
        return NextResponse.json(
            { error: "Failed to load article" },
            { status: 500, headers: { "Cache-Control": "no-store" } }
        );
    }
}
