import { NextRequest, NextResponse } from "next/server";
import { ALL_AUTH_ROLES, requireRole } from "@/lib/auth-guard";
import { verifySameOrigin } from "@/lib/csrf";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { bookmarkSchema } from "@/lib/validations";

export const dynamic = "force-dynamic";

const MAX_BOOKMARKS_PER_USER = 200;

export async function GET(req: NextRequest) {
    try {
        const auth = await requireRole(ALL_AUTH_ROLES, req);
        if (!auth.ok) {
            return auth.response;
        }

        if (!hasDatabaseUrl) {
            return NextResponse.json({ bookmarks: [] }, { headers: { "Cache-Control": "no-store" } });
        }

        const targetType = req.nextUrl.searchParams.get("targetType")?.toUpperCase();
        const where = {
            userId: auth.user.id,
            ...(targetType === "OFFICE" || targetType === "PLACE" ? { targetType } : {}),
        };

        const bookmarks = await prisma.userBookmark.findMany({
            where,
            orderBy: { createdAt: "desc" },
            take: MAX_BOOKMARKS_PER_USER,
        });

        return NextResponse.json({ bookmarks }, { headers: { "Cache-Control": "no-store" } });
    } catch (error) {
        console.error("User Bookmarks GET Error:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}

export async function POST(req: Request) {
    try {
        const csrf = verifySameOrigin(req);
        if (!csrf.ok) {
            return NextResponse.json(
                { error: csrf.error },
                { status: 403, headers: { "Cache-Control": "no-store" } }
            );
        }

        const auth = await requireRole(ALL_AUTH_ROLES, req);
        if (!auth.ok) {
            return auth.response;
        }

        if (!hasDatabaseUrl) {
            return NextResponse.json({ error: "Database unavailable" }, { status: 503 });
        }

        const body = await req.json();
        const parsed = bookmarkSchema.safeParse(body);
        if (!parsed.success) {
            return NextResponse.json(
                { error: parsed.error.issues[0]?.message || "Invalid bookmark payload" },
                { status: 400, headers: { "Cache-Control": "no-store" } }
            );
        }

        const { targetType, targetSlug, label, subtitle, postalCode } = parsed.data;

        const existingCount = await prisma.userBookmark.count({ where: { userId: auth.user.id } });
        if (existingCount >= MAX_BOOKMARKS_PER_USER) {
            return NextResponse.json(
                { error: `Maximum of ${MAX_BOOKMARKS_PER_USER} saved items reached` },
                { status: 400, headers: { "Cache-Control": "no-store" } }
            );
        }

        const bookmark = await prisma.userBookmark.upsert({
            where: {
                userId_targetType_targetSlug: {
                    userId: auth.user.id,
                    targetType,
                    targetSlug,
                },
            },
            update: {
                label,
                subtitle: subtitle || null,
                postalCode: postalCode || null,
            },
            create: {
                userId: auth.user.id,
                targetType,
                targetSlug,
                label,
                subtitle: subtitle || null,
                postalCode: postalCode || null,
            },
        });

        return NextResponse.json(
            { success: true, bookmark },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("User Bookmarks POST Error:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}

export async function DELETE(req: NextRequest) {
    try {
        const csrf = verifySameOrigin(req);
        if (!csrf.ok) {
            return NextResponse.json(
                { error: csrf.error },
                { status: 403, headers: { "Cache-Control": "no-store" } }
            );
        }

        const auth = await requireRole(ALL_AUTH_ROLES, req);
        if (!auth.ok) {
            return auth.response;
        }

        const sp = req.nextUrl.searchParams;
        const id = sp.get("id")?.trim();
        const targetType = sp.get("targetType")?.trim().toUpperCase();
        const targetSlug = sp.get("targetSlug")?.trim();

        if (id) {
            await prisma.userBookmark.deleteMany({
                where: { id, userId: auth.user.id },
            });
            return NextResponse.json({ success: true }, { headers: { "Cache-Control": "no-store" } });
        }

        if ((targetType === "OFFICE" || targetType === "PLACE") && targetSlug) {
            await prisma.userBookmark.deleteMany({
                where: { userId: auth.user.id, targetType, targetSlug },
            });
            return NextResponse.json({ success: true }, { headers: { "Cache-Control": "no-store" } });
        }

        return NextResponse.json(
            { error: "Provide id or targetType + targetSlug" },
            { status: 400, headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("User Bookmarks DELETE Error:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}
