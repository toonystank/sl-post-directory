import { NextResponse } from "next/server";
import { requireRole } from "@/lib/auth-guard";
import { verifySameOrigin } from "@/lib/csrf";
import { prisma } from "@/lib/prisma";
import fs from "fs";
import path from "path";
import { parseFrontmatter, markdownToHtml, calculateReadingTime, normalizeBlogCategory } from "@/lib/blog";
import { sanitizeRichHtml } from "@/lib/sanitize-html";

export async function POST(req: Request) {
    const csrf = verifySameOrigin(req);
    if (!csrf.ok) {
        return NextResponse.json({ error: csrf.error }, { status: 403 });
    }

    const auth = await requireRole(["SUPER_ADMIN", "ADMIN"], req);
    if (!auth.ok) {
        return auth.response;
    }

    try {
        const contentDir = path.join(process.cwd(), "src", "content", "blog");
        if (!fs.existsSync(contentDir)) {
            return NextResponse.json({ error: "Content directory not found" }, { status: 404 });
        }

        const files = fs.readdirSync(contentDir).filter(f => f.endsWith(".md"));
        let migratedCount = 0;

        for (const filename of files) {
            const filePath = path.join(contentDir, filename);
            const fileContent = fs.readFileSync(filePath, "utf-8");
            const slug = filename.replace(/\.md$/, "");

            const { data, content } = parseFrontmatter(fileContent);
            const htmlContent = sanitizeRichHtml(markdownToHtml(content));

            const existing = await prisma.blogPost.findUnique({ where: { slug } });
            
            if (!existing) {
                await prisma.blogPost.create({
                    data: {
                        slug,
                        title: data.title || slug,
                        excerpt: data.excerpt || "",
                        date: data.date ? new Date(data.date) : new Date(),
                        author: data.author || "Unknown",
                        tags: Array.isArray(data.tags) ? data.tags : [],
                        contentHtml: htmlContent,
                        readingTime: calculateReadingTime(content),
                        published: String(data.published ?? "true").trim().toLowerCase() !== "false",
                        category: normalizeBlogCategory(typeof data.category === "string" ? data.category : undefined),
                        featured: String(data.featured || "").toLowerCase() === "true",
                        coverImage: typeof data.coverImage === "string" && data.coverImage ? data.coverImage : null,
                        coverCaption: typeof data.coverCaption === "string" && data.coverCaption ? data.coverCaption : null,
                        sourceUrl: typeof data.sourceUrl === "string" && data.sourceUrl ? data.sourceUrl : null,
                    }
                });
                migratedCount++;
            }
        }

        return NextResponse.json({ success: true, migratedCount });
    } catch (error) {
        console.error("Migration error:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}
