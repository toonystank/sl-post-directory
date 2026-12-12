import { NextResponse } from "next/server";
import { getAllPosts } from "@/lib/blog";
import { buildRssXml } from "@/lib/rss";
import { getSiteUrl } from "@/lib/site";

export const revalidate = 86400;

export async function GET() {
    const posts = await getAllPosts();
    const xml = buildRssXml(posts, getSiteUrl());

    return new NextResponse(xml, {
        status: 200,
        headers: {
            "Content-Type": "application/rss+xml; charset=utf-8",
            "Cache-Control": "public, s-maxage=86400, stale-while-revalidate=604800",
        },
    });
}
