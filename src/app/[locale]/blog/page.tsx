import type { Metadata } from "next";
import { setRequestLocale } from "next-intl/server";
import { extractSourceDomain, getAllPosts, resolveLocalizedBlogPost } from "@/lib/blog";
import { getUpcomingPostalHoliday } from "@/lib/holidays";
import { getLocalizedPageMetadata } from "@/lib/seo-office";
import {
    buildLocalizedAlternates,
    buildLocalizedUrl,
    getDefaultOpenGraphImages,
    getOgLocale,
} from "@/lib/site";
import NewsFeedClient from "@/components/blog/NewsFeedClient";

export const revalidate = 3600;

export async function generateMetadata({
    params,
}: {
    params: Promise<{ locale: string }>;
}): Promise<Metadata> {
    const { locale } = await params;
    const { title, description } = getLocalizedPageMetadata("blog", locale);
    return {
        title,
        description,
        alternates: buildLocalizedAlternates("/blog", locale),
        openGraph: {
            title: `${title} | Lanka Post`,
            description,
            url: buildLocalizedUrl("/blog", locale),
            locale: getOgLocale(locale),
            images: getDefaultOpenGraphImages(`${title} | Lanka Post`),
        },
    };
}

export default async function BlogPage({
    params,
}: {
    params: Promise<{ locale: string }>;
}) {
    const { locale } = await params;
    setRequestLocale(locale);
    const posts = await getAllPosts();
    const holidayStatus = getUpcomingPostalHoliday(locale);

    const serializedPosts = posts.map((post) => {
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
            author: post.author,
            sourceUrl: post.sourceUrl ?? null,
            sourceDomain: extractSourceDomain(post.sourceUrl),
            availableLocales: localized.availableLocales,
            breakingUntil: post.breakingUntil ? post.breakingUntil.toISOString() : null,
        };
    });

    return <NewsFeedClient posts={serializedPosts} holidayStatus={holidayStatus} />;
}
