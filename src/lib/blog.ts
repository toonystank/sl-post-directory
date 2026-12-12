import fs from "fs";
import path from "path";
import { cache } from "react";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { sanitizeRichHtml } from "@/lib/sanitize-html";
import type { BlogPost } from "@prisma/client";

// Keep this type for backward compatibility where needed, 
// though we now use Prisma's BlogPost type natively
export type { BlogPost };

export const BLOG_CATEGORIES = ["NEWS", "ALERT", "TARIFF", "GUIDE"] as const;
export type BlogCategory = (typeof BLOG_CATEGORIES)[number];

export function normalizeBlogCategory(raw?: string | null): BlogCategory {
    const upper = String(raw || "").trim().toUpperCase();
    if (upper === "NEWS" || upper === "ALERT" || upper === "TARIFF" || upper === "GUIDE") {
        return upper;
    }
    return "GUIDE";
}

const CONTENT_DIR = path.join(process.cwd(), "src", "content", "blog");

export function calculateReadingTime(text: string): number {
    // Strip HTML tags for word count
    const strippedText = text.replace(/<[^>]*>?/gm, '');
    const words = strippedText.split(/\s+/).filter(Boolean).length;
    return Math.max(1, Math.ceil(words / 200));
}

export type BlogLocaleCode = "en" | "si" | "ta";

export interface LocalizableBlogPost {
    title: string;
    excerpt: string;
    contentHtml: string;
    readingTime: number;
    titleSi?: string | null;
    excerptSi?: string | null;
    contentHtmlSi?: string | null;
    titleTa?: string | null;
    excerptTa?: string | null;
    contentHtmlTa?: string | null;
}

export interface LocalizedBlogContent {
    title: string;
    excerpt: string;
    contentHtml: string;
    readingTime: number;
    activeLocale: BlogLocaleCode;
    availableLocales: BlogLocaleCode[];
}

export function resolveLocalizedBlogPost(
    post: LocalizableBlogPost,
    locale: string = "en"
): LocalizedBlogContent {
    const hasSi = Boolean(post.titleSi?.trim() && post.contentHtmlSi?.trim());
    const hasTa = Boolean(post.titleTa?.trim() && post.contentHtmlTa?.trim());
    const availableLocales: BlogLocaleCode[] = ["en"];
    if (hasSi) availableLocales.push("si");
    if (hasTa) availableLocales.push("ta");

    if (locale === "si" && hasSi) {
        const html = post.contentHtmlSi!.trim();
        return {
            title: post.titleSi!.trim(),
            excerpt: post.excerptSi?.trim() || post.excerpt,
            contentHtml: html,
            readingTime: calculateReadingTime(html),
            activeLocale: "si",
            availableLocales,
        };
    }

    if (locale === "ta" && hasTa) {
        const html = post.contentHtmlTa!.trim();
        return {
            title: post.titleTa!.trim(),
            excerpt: post.excerptTa?.trim() || post.excerpt,
            contentHtml: html,
            readingTime: calculateReadingTime(html),
            activeLocale: "ta",
            availableLocales,
        };
    }

    return {
        title: post.title,
        excerpt: post.excerpt,
        contentHtml: post.contentHtml,
        readingTime: post.readingTime,
        activeLocale: "en",
        availableLocales,
    };
}

export function extractSourceDomain(sourceUrl?: string | null): string | null {
    if (!sourceUrl || typeof sourceUrl !== "string") return null;
    try {
        const parsed = new URL(sourceUrl.trim());
        if (parsed.protocol !== "https:" && parsed.protocol !== "http:") return null;
        return parsed.hostname.replace(/^www\./i, "");
    } catch {
        return null;
    }
}

export interface FrontmatterData {
    title?: string;
    excerpt?: string;
    date?: string;
    author?: string;
    tags?: string[];
    category?: string;
    coverImage?: string;
    coverCaption?: string;
    featured?: string;
    sourceUrl?: string;
    [key: string]: string | string[] | undefined;
}

// Keep the old markdown function only for the migration script
export function parseFrontmatter(fileContent: string): { data: FrontmatterData; content: string } {
    const normalized = fileContent.replace(/\r\n/g, "\n").replace(/\r/g, "\n");
    const match = normalized.match(/^---\s*\n([\s\S]*?)\n---\s*\n([\s\S]*)$/);
    if (!match) return { data: {}, content: normalized };

    const frontmatter = match[1];
    const content = match[2].trim();
    const data: FrontmatterData = {};

    for (const line of frontmatter.split("\n")) {
        const colonIdx = line.indexOf(":");
        if (colonIdx === -1) continue;
        const key = line.slice(0, colonIdx).trim();
        let value = line.slice(colonIdx + 1).trim();

        if ((value.startsWith('"') && value.endsWith('"')) || (value.startsWith("'") && value.endsWith("'"))) {
            value = value.slice(1, -1);
        }

        if (value.startsWith("[") && value.endsWith("]")) {
            data[key] = value
                .slice(1, -1)
                .split(",")
                .map(s => s.trim().replace(/^["']|["']$/g, ""));
        } else {
            data[key] = value;
        }
    }

    return { data, content };
}

function escapeInlineHtml(text: string): string {
    return text
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;");
}

function formatInlineMarkdown(text: string): string {
    const codeTokens: string[] = [];
    let processed = text.replace(/`([^`]+)`/g, (_m, code: string) => {
        const token = `@@CODE_${codeTokens.length}@@`;
        codeTokens.push(`<code>${escapeInlineHtml(code)}</code>`);
        return token;
    });

    processed = processed.replace(/\[([^\]]+)\]\(([^)]+)\)/g, (_m, label: string, href: string) => {
        const trimmed = href.trim();
        const isInternal =
            (trimmed.startsWith("/") && !trimmed.startsWith("//") && !trimmed.startsWith("/\\")) ||
            trimmed.startsWith("#");
        const isExternal = /^https?:\/\//i.test(trimmed);
        if (!isInternal && !isExternal) return label;
        const safeHref = trimmed.replace(/"/g, "&quot;");
        if (isExternal) {
            return `<a href="${safeHref}" class="text-primary" target="_blank" rel="noopener noreferrer">${label}</a>`;
        }
        return `<a href="${safeHref}" class="text-primary">${label}</a>`;
    });

    processed = processed.replace(/\*\*(.+?)\*\*/g, "<strong>$1</strong>");
    processed = processed.replace(/(^|[^*])\*([^*]+?)\*(?!\*)/g, "$1<em>$2</em>");

    for (let i = 0; i < codeTokens.length; i++) {
        processed = processed.replace(`@@CODE_${i}@@`, codeTokens[i]);
    }
    return processed;
}

const TABLE_SEPARATOR_RE = /^\|\s*:?-{3,}:?\s*(\|\s*:?-{3,}:?\s*)+\|?$/;

function splitTableRow(line: string): string[] {
    const trimmed = line.trim().replace(/^\|/, "").replace(/\|$/, "");
    return trimmed.split("|").map((cell) => cell.trim());
}

export function markdownToHtml(markdown: string): string {
    const normalized = (markdown || "").replace(/\r\n/g, "\n").replace(/\r/g, "\n");
    const lines = normalized.split("\n");
    const output: string[] = [];
    let i = 0;

    while (i < lines.length) {
        const line = lines[i];
        const trimmed = line.trim();

        if (!trimmed) {
            i++;
            continue;
        }

        // Headings
        const h3Match = trimmed.match(/^###\s+(.+)$/);
        if (h3Match) {
            output.push(`<h3>${formatInlineMarkdown(h3Match[1])}</h3>`);
            i++;
            continue;
        }
        const h2Match = trimmed.match(/^##\s+(.+)$/);
        if (h2Match) {
            output.push(`<h2>${formatInlineMarkdown(h2Match[1])}</h2>`);
            i++;
            continue;
        }

        // Markdown table
        if (
            trimmed.startsWith("|") &&
            i + 1 < lines.length &&
            TABLE_SEPARATOR_RE.test(lines[i + 1].trim())
        ) {
            const headers = splitTableRow(trimmed);
            i += 2;
            const bodyRows: string[][] = [];
            while (i < lines.length && lines[i].trim().startsWith("|")) {
                bodyRows.push(splitTableRow(lines[i]));
                i++;
            }
            const thead = `<thead><tr>${headers.map((h) => `<th>${formatInlineMarkdown(h)}</th>`).join("")}</tr></thead>`;
            const tbody =
                bodyRows.length > 0
                    ? `<tbody>${bodyRows
                          .map(
                              (row) =>
                                  `<tr>${headers
                                      .map((_, idx) => `<td>${formatInlineMarkdown(row[idx] ?? "")}</td>`)
                                      .join("")}</tr>`
                          )
                          .join("")}</tbody>`
                    : "";
            output.push(`<div class="overflow-x-auto my-6"><table>${thead}${tbody}</table></div>`);
            continue;
        }

        // Blockquotes
        if (trimmed.startsWith("> ")) {
            const quoteLines: string[] = [];
            while (i < lines.length && lines[i].trim().startsWith("> ")) {
                quoteLines.push(lines[i].trim().slice(2).trim());
                i++;
            }
            output.push(`<blockquote><p>${formatInlineMarkdown(quoteLines.join(" "))}</p></blockquote>`);
            continue;
        }

        // Unordered list
        if (/^-\s+/.test(trimmed)) {
            const items: string[] = [];
            while (i < lines.length && /^-\s+/.test(lines[i].trim())) {
                items.push(`<li>${formatInlineMarkdown(lines[i].trim().replace(/^-\s+/, ""))}</li>`);
                i++;
            }
            output.push(`<ul>${items.join("")}</ul>`);
            continue;
        }

        // Ordered list
        if (/^\d+\.\s+/.test(trimmed)) {
            const items: string[] = [];
            while (i < lines.length && /^\d+\.\s+/.test(lines[i].trim())) {
                items.push(`<li>${formatInlineMarkdown(lines[i].trim().replace(/^\d+\.\s+/, ""))}</li>`);
                i++;
            }
            output.push(`<ol>${items.join("")}</ol>`);
            continue;
        }

        // Paragraph
        const paraLines: string[] = [];
        while (i < lines.length) {
            const cur = lines[i].trim();
            if (
                !cur ||
                /^#{2,3}\s+/.test(cur) ||
                cur.startsWith("> ") ||
                /^-\s+/.test(cur) ||
                /^\d+\.\s+/.test(cur) ||
                (cur.startsWith("|") && i + 1 < lines.length && TABLE_SEPARATOR_RE.test(lines[i + 1].trim()))
            ) {
                break;
            }
            paraLines.push(cur);
            i++;
        }
        if (paraLines.length > 0) {
            output.push(`<p>${formatInlineMarkdown(paraLines.join(" "))}</p>`);
        }
    }

    return sanitizeRichHtml(output.join("\n"));
}

// --- LOCAL MARKDOWN FALLBACK & DATABASE FETCHING LOGIC ---

function sortPosts(posts: BlogPost[]): BlogPost[] {
    return [...posts].sort((a, b) => {
        if (a.featured !== b.featured) return a.featured ? -1 : 1;
        return new Date(b.date).getTime() - new Date(a.date).getTime();
    });
}

function getLocalMarkdownPosts(): BlogPost[] {
    if (!fs.existsSync(CONTENT_DIR)) {
        return [];
    }

    try {
        const files = fs
            .readdirSync(CONTENT_DIR)
            .filter((file) => file.endsWith(".md"));

        const posts = files.map((file): BlogPost => {
            const slug = file.replace(/\.md$/, "");
            const raw = fs.readFileSync(path.join(CONTENT_DIR, file), "utf8");
            const { data, content } = parseFrontmatter(raw);
            const htmlContent = markdownToHtml(content);
            const dateStr = typeof data.date === "string" && data.date ? data.date : "2026-01-01";
            const parsedDate = new Date(dateStr);
            const validDate = Number.isNaN(parsedDate.getTime())
                ? new Date("2026-01-01T00:00:00Z")
                : parsedDate;
            const tags = Array.isArray(data.tags)
                ? data.tags.map(String).filter(Boolean)
                : [];
            const isPublished = String(data.published ?? "true").trim().toLowerCase() !== "false";

            return {
                id: `local-${slug}`,
                slug,
                title: String(data.title || slug.replace(/-/g, " ")),
                excerpt: String(data.excerpt || ""),
                date: validDate,
                author: String(data.author || "SL Post Directory Team"),
                tags,
                contentHtml: htmlContent,
                titleSi: typeof data.titleSi === "string" && data.titleSi ? data.titleSi : null,
                excerptSi: typeof data.excerptSi === "string" && data.excerptSi ? data.excerptSi : null,
                contentHtmlSi: null,
                titleTa: typeof data.titleTa === "string" && data.titleTa ? data.titleTa : null,
                excerptTa: typeof data.excerptTa === "string" && data.excerptTa ? data.excerptTa : null,
                contentHtmlTa: null,
                readingTime: calculateReadingTime(htmlContent),
                published: isPublished,
                category: normalizeBlogCategory(typeof data.category === "string" ? data.category : undefined),
                coverImage: typeof data.coverImage === "string" && data.coverImage ? data.coverImage : null,
                coverCaption: typeof data.coverCaption === "string" && data.coverCaption ? data.coverCaption : null,
                featured: String(data.featured || "").toLowerCase() === "true",
                sourceUrl: typeof data.sourceUrl === "string" && data.sourceUrl ? data.sourceUrl : null,
                createdAt: validDate,
                updatedAt: validDate,
            };
        });

        return sortPosts(posts.filter((post) => post.published));
    } catch {
        return [];
    }
}

export async function getAllPosts(): Promise<BlogPost[]> {
    const localPosts = getLocalMarkdownPosts();
    if (!hasDatabaseUrl) {
        return localPosts;
    }

    try {
        const [publishedDbPosts, allDbSlugs] = await Promise.all([
            prisma.blogPost.findMany({
                where: { published: true },
                orderBy: [{ featured: "desc" }, { date: "desc" }],
            }),
            prisma.blogPost.findMany({
                select: { slug: true },
            }),
        ]);
        const managedSlugs = new Set(allDbSlugs.map((row) => row.slug));
        const unmigratedLocal = localPosts.filter((post) => !managedSlugs.has(post.slug));
        return sortPosts([...publishedDbPosts, ...unmigratedLocal]);
    } catch {
        return localPosts;
    }
}

export const getPostBySlug = cache(async function getPostBySlug(slug: string): Promise<BlogPost | null> {
    if (!hasDatabaseUrl) {
        return getLocalMarkdownPosts().find((post) => post.slug === slug && post.published) ?? null;
    }

    try {
        const post = await prisma.blogPost.findFirst({
            where: { slug, published: true },
        });
        if (post) return post;
        const dbExisting = await prisma.blogPost.findUnique({
            where: { slug },
            select: { slug: true },
        });
        if (dbExisting) return null;
        return getLocalMarkdownPosts().find((p) => p.slug === slug && p.published) ?? null;
    } catch {
        return getLocalMarkdownPosts().find((post) => post.slug === slug && post.published) ?? null;
    }
});

export async function getLatestPosts(count: number): Promise<BlogPost[]> {
    const all = await getAllPosts();
    return all.slice(0, count);
}

export function selectRelatedPosts(posts: BlogPost[], current: BlogPost, count = 3): BlogPost[] {
    const currentTags = new Set(current.tags.map((t) => t.toLowerCase()));
    const currentCategory = (current.category || "GUIDE").toUpperCase();

    return posts
        .filter((post) => post.slug !== current.slug && post.published)
        .map((post) => {
            const sharedTags = post.tags.reduce(
                (acc, tag) => acc + (currentTags.has(tag.toLowerCase()) ? 1 : 0),
                0
            );
            const sameCategory = (post.category || "GUIDE").toUpperCase() === currentCategory ? 2 : 0;
            return {
                post,
                score: sharedTags * 3 + sameCategory,
                dateMs: new Date(post.date).getTime(),
            };
        })
        .sort((a, b) => {
            if (b.score !== a.score) return b.score - a.score;
            return b.dateMs - a.dateMs;
        })
        .slice(0, count)
        .map((entry) => entry.post);
}

export async function getFeaturedAlert(): Promise<BlogPost | null> {
    const localFallback = () =>
        getLocalMarkdownPosts().find((post) => post.published && post.featured && post.category === "ALERT") ?? null;

    if (!hasDatabaseUrl) {
        return localFallback();
    }

    try {
        const alert = await prisma.blogPost.findFirst({
            where: { published: true, featured: true, category: "ALERT" },
            orderBy: { date: "desc" },
        });
        return alert ?? localFallback();
    } catch {
        return localFallback();
    }
}
