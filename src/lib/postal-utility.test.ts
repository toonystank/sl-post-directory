import test from "node:test";
import assert from "node:assert/strict";
import { extractSourceDomain, resolveLocalizedBlogPost, type BlogPost } from "./blog";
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
            breakingUntil: null,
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
