import type { BlogPost } from "@/lib/blog";

export function escapeXml(value: string): string {
    return value
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&apos;");
}

function normalizeBaseUrl(siteUrl: string): string {
    return siteUrl.replace(/\/+$/, "");
}

export function buildRssXml(posts: BlogPost[], siteUrl: string): string {
    const base = normalizeBaseUrl(siteUrl);
    const items = posts.slice(0, 30);
    const lastBuild = items.length > 0 ? new Date(items[0].date) : new Date();

    const itemsXml = items
        .map((post) => {
            const link = `${base}/blog/${encodeURIComponent(post.slug)}`;
            const pubDate = new Date(post.date).toUTCString();
            const category = post.category || "GUIDE";
            const description =
                post.excerpt?.trim() ||
                post.contentHtml.replace(/<[^>]*>?/gm, " ").replace(/\s+/g, " ").trim().slice(0, 280);

            return [
                "    <item>",
                `      <title>${escapeXml(post.title)}</title>`,
                `      <link>${escapeXml(link)}</link>`,
                `      <guid isPermaLink="true">${escapeXml(link)}</guid>`,
                `      <pubDate>${escapeXml(pubDate)}</pubDate>`,
                `      <category>${escapeXml(category)}</category>`,
                `      <description>${escapeXml(description)}</description>`,
                "    </item>",
            ].join("\n");
        })
        .join("\n");

    return [
        '<?xml version="1.0" encoding="UTF-8"?>',
        '<rss version="2.0" xmlns:atom="http://www.w3.org/2005/Atom">',
        "  <channel>",
        "    <title>Lanka Post — Postal News, Service Alerts &amp; Tariffs</title>",
        `    <link>${escapeXml(`${base}/blog`)}</link>`,
        `    <atom:link href="${escapeXml(`${base}/rss.xml`)}" rel="self" type="application/rss+xml" />`,
        "    <description>Independent Sri Lanka Post service alerts, 2026 postage tariff revisions, postal dispatches, and mailing guides.</description>",
        "    <language>en-lk</language>",
        `    <lastBuildDate>${escapeXml(lastBuild.toUTCString())}</lastBuildDate>`,
        itemsXml,
        "  </channel>",
        "</rss>",
    ].join("\n");
}
