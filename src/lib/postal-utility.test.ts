import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import {
    BLOG_CATEGORIES,
    calculateReadingTime,
    extractSourceDomain,
    markdownToHtml,
    normalizeBlogCategory,
    parseFrontmatter,
    resolveLocalizedBlogPost,
    selectRelatedPosts,
    type BlogPost,
} from "./blog";
import { buildRssXml, escapeXml } from "./rss";
import { getUpcomingPostalHoliday } from "./holidays";
import { getServerRateConfig } from "./server-rates";
import { DEFAULT_RATE_CONFIG } from "./postage-rates";

test("resolveLocalizedBlogPost resolves EN default, SI/TA translations, and availableLocales", () => {
    const post = {
        title: "2026 Tariff Revision",
        excerpt: "English summary",
        contentHtml: "<p>English body</p>",
        readingTime: 1,
        titleSi: "2026 ගාස්තු සංශෝධනය",
        excerptSi: "සිංහල සාරාංශය",
        contentHtmlSi: "<p>සිංහල විස්තරය</p>",
        titleTa: null,
        excerptTa: null,
        contentHtmlTa: null,
    };

    const en = resolveLocalizedBlogPost(post, "en");
    assert.equal(en.title, "2026 Tariff Revision");
    assert.equal(en.activeLocale, "en");
    assert.deepEqual(en.availableLocales, ["en", "si"]);

    const si = resolveLocalizedBlogPost(post, "si");
    assert.equal(si.title, "2026 ගාස්තු සංශෝධනය");
    assert.equal(si.excerpt, "සිංහල සාරාංශය");
    assert.equal(si.activeLocale, "si");

    // Tamil missing -> gracefully falls back to English
    const ta = resolveLocalizedBlogPost(post, "ta");
    assert.equal(ta.title, "2026 Tariff Revision");
    assert.equal(ta.activeLocale, "en");
});

test("extractSourceDomain parses valid http/https hostnames and rejects unsafe URLs", () => {
    assert.equal(extractSourceDomain("https://www.slpost.gov.lk/circulars/2026"), "slpost.gov.lk");
    assert.equal(extractSourceDomain("http://bepost.lk/news"), "bepost.lk");
    assert.equal(extractSourceDomain("javascript:alert(1)"), null);
    assert.equal(extractSourceDomain(""), null);
});

test("escapeXml and buildRssXml produce valid escaped RSS 2.0 XML", () => {
    assert.equal(escapeXml(`A & B <tag> "quote" 'apos'`), "A &amp; B &lt;tag&gt; &quot;quote&quot; &apos;apos&apos;");

    const now = new Date("2026-11-29T10:00:00.000Z");
    const samplePosts: BlogPost[] = [
        {
            id: "1",
            slug: "ems-holiday-cutoff",
            title: "EMS & Air Mail Cut-Off <2026>",
            excerpt: "Important \"holiday\" dispatch schedule.",
            date: now,
            author: "Lanka Post",
            tags: ["EMS"],
            contentHtml: "<p>Details</p>",
            titleSi: null,
            excerptSi: null,
            contentHtmlSi: null,
            titleTa: null,
            excerptTa: null,
            contentHtmlTa: null,
            readingTime: 2,
            published: true,
            category: "ALERT",
            coverImage: null,
            coverCaption: null,
            featured: true,
            sourceUrl: "https://slpost.gov.lk",
            createdAt: now,
            updatedAt: now,
        },
    ];

    const xml = buildRssXml(samplePosts, "https://lankapost.vercel.app/");
    assert.match(xml, /^<\?xml version="1\.0" encoding="UTF-8"\?>/);
    assert.match(xml, /<rss version="2\.0"/);
    assert.match(xml, /<title>EMS &amp; Air Mail Cut-Off &lt;2026&gt;<\/title>/);
    assert.match(xml, /<link>https:\/\/lankapost\.vercel\.app\/blog\/ems-holiday-cutoff<\/link>/);
    assert.match(xml, /<category>ALERT<\/category>/);
});

test("getUpcomingPostalHoliday detects today's holiday and next upcoming holiday beyond 7 days", () => {
    // 2026-05-12 is Vesak Full Moon Poya (05:30 UTC = 11:00 Asia/Colombo)
    const vesakDay = new Date("2026-05-12T05:30:00.000Z");
    const vesakInfo = getUpcomingPostalHoliday("en", vesakDay);
    assert.equal(vesakInfo.isTodayHoliday, true);
    assert.equal(vesakInfo.todayName, "Vesak Full Moon Poya");
    assert.ok(vesakInfo.nextHoliday);
    assert.equal(vesakInfo.nextHoliday?.name, "Day after Vesak");

    // 2026-11-10 has no holiday within 7 days (next is 12-05 Unduvap Poya, 25 days away)
    const novDay = new Date("2026-11-10T05:30:00.000Z");
    const novInfo = getUpcomingPostalHoliday("en", novDay);
    assert.equal(novInfo.isTodayHoliday, false);
    assert.equal(novInfo.todayName, null);
    assert.equal(novInfo.nextHoliday?.name, "Unduvap Full Moon Poya");
    assert.equal(novInfo.nextHoliday?.daysUntil, 25);
});

test("getServerRateConfig returns valid merged RateConfig", async () => {
    const config = await getServerRateConfig();
    assert.ok(config.domesticServices.length >= DEFAULT_RATE_CONFIG.domesticServices.length);
    assert.ok(config.emsCountries.length >= DEFAULT_RATE_CONFIG.emsCountries.length);
    assert.ok(config.emsZones.length >= DEFAULT_RATE_CONFIG.emsZones.length);
});

test("markdownToHtml renders tables, lists, blockquotes, inline code, safe links, and CRLF cleanly", () => {
    const md = [
        "## Domestic Rates",
        "",
        "| Service | Rate |",
        "| :--- | :--- |",
        "| `Letter` | **Rs. 70** |",
        "",
        "> Tip: Check *exact* fees on [Calculator](/calculator) or [SL Post](https://slpost.gov.lk).",
        "",
        "1. Weigh item",
        "2. Pay at counter",
    ].join("\r\n");

    const html = markdownToHtml(md);
    assert.match(html, /<h2>Domestic Rates<\/h2>/);
    assert.match(html, /<table><thead><tr><th>Service<\/th><th>Rate<\/th><\/tr><\/thead><tbody><tr><td><code>Letter<\/code><\/td><td><strong>Rs\. 70<\/strong><\/td><\/tr><\/tbody><\/table>/);
    assert.match(html, /<blockquote><p>Tip: Check <em>exact<\/em> fees on <a href="\/calculator"[^>]*>Calculator<\/a> or <a href="https:\/\/slpost\.gov\.lk"[^>]*target="_blank"[^>]*rel="noopener noreferrer"[^>]*>SL Post<\/a>\.<\/p><\/blockquote>/);
    assert.equal(/href="\/calculator"[^>]*target="_blank"/.test(html), false);
    assert.match(html, /<ol><li>Weigh item<\/li><li>Pay at counter<\/li><\/ol>/);
});

test("selectRelatedPosts excludes current post, prioritizes shared tags and category, and caps count", () => {
    const makePost = (slug: string, category: string, tags: string[], date: string): BlogPost => {
        const d = new Date(date);
        return {
            id: slug,
            slug,
            title: slug,
            excerpt: slug,
            date: d,
            author: "Lanka Post",
            tags,
            contentHtml: "<p>Body</p>",
            titleSi: null,
            excerptSi: null,
            contentHtmlSi: null,
            titleTa: null,
            excerptTa: null,
            contentHtmlTa: null,
            readingTime: 3,
            published: true,
            category,
            coverImage: null,
            coverCaption: null,
            featured: false,
            sourceUrl: null,
            createdAt: d,
            updatedAt: d,
        };
    };

    const current = makePost("current", "TARIFF", ["cod", "tariffs"], "2026-11-30");
    const bestMatch = makePost("best", "TARIFF", ["cod", "tariffs", "2026"], "2026-11-10");
    const tagMatch = makePost("tag-only", "GUIDE", ["cod"], "2026-11-29");
    const catMatch = makePost("cat-only", "TARIFF", ["international"], "2026-11-28");
    const unrelated = makePost("unrelated", "NEWS", ["holidays"], "2026-11-30");

    const related = selectRelatedPosts([current, unrelated, catMatch, tagMatch, bestMatch], current, 3);
    assert.equal(related.length, 3);
    assert.deepEqual(
        related.map((p) => p.slug),
        ["best", "tag-only", "cat-only"]
    );
});

test("all local blog markdown articles parse cleanly with valid metadata and safe HTML", () => {
    const contentDir = path.join(process.cwd(), "src", "content", "blog");
    const files = fs.readdirSync(contentDir).filter((f) => f.endsWith(".md"));
    assert.equal(files.length, 9);

    for (const file of files) {
        const raw = fs.readFileSync(path.join(contentDir, file), "utf8");
        const { data, content } = parseFrontmatter(raw);
        const title = String(data.title || "").trim();
        const excerpt = String(data.excerpt || "").trim();
        const date = new Date(String(data.date || ""));
        const category = normalizeBlogCategory(typeof data.category === "string" ? data.category : undefined);
        const html = markdownToHtml(content);
        const readingTime = calculateReadingTime(html);

        assert.ok(title.length > 10, `${file} should have a descriptive title`);
        assert.ok(excerpt.length > 20, `${file} should have a descriptive excerpt`);
        assert.equal(Number.isNaN(date.getTime()), false, `${file} should have a valid date`);
        assert.ok(BLOG_CATEGORIES.includes(category), `${file} should have a valid category`);
        assert.ok(readingTime >= 2, `${file} should have readingTime >= 2 (got ${readingTime})`);
        assert.equal(html.includes("<script"), false, `${file} should not contain script tags`);
        assert.equal(html.includes("javascript:"), false, `${file} should not contain javascript: URLs`);
    }
});
