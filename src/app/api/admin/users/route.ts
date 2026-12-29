import { NextRequest, NextResponse } from "next/server";
import { Prisma } from "@prisma/client";
import { requireRole } from "@/lib/auth-guard";
import { verifySameOrigin } from "@/lib/csrf";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { adminCreateUserSchema } from "@/lib/validations";
import bcrypt from "bcrypt";

export const dynamic = "force-dynamic";

export async function GET(req: NextRequest) {
    try {
        const auth = await requireRole(["SUPER_ADMIN"], req);
        if (!auth.ok) {
            return auth.response;
        }

        if (!hasDatabaseUrl) {
            return NextResponse.json({ users: [], total: 0 }, { headers: { "Cache-Control": "no-store" } });
        }

        const sp = req.nextUrl.searchParams;
        const q = (sp.get("q") || "").trim().slice(0, 100);
        const roleFilter = (sp.get("role") || "").trim().toUpperCase();
        const statusFilter = (sp.get("status") || "").trim().toUpperCase();

        const where: Prisma.UserWhereInput = {};
        if (roleFilter && ["CONTRIBUTOR", "MODERATOR", "ADMIN", "SUPER_ADMIN"].includes(roleFilter)) {
            where.role = roleFilter;
        }
        if (statusFilter === "ACTIVE" || statusFilter === "SUSPENDED") {
            where.status = statusFilter;
        } else if (statusFilter === "UNVERIFIED") {
            where.emailVerified = null;
        } else if (statusFilter === "NO_2FA") {
            where.twoFactorEnabled = false;
        }
        if (q) {
            where.OR = [
                { name: { contains: q, mode: "insensitive" } },
                { email: { contains: q, mode: "insensitive" } },
                { district: { contains: q, mode: "insensitive" } },
            ];
        }

        const now = new Date();
        const users = await prisma.user.findMany({
            where,
            select: {
                id: true,
                name: true,
                email: true,
                role: true,
                status: true,
                avatarUrl: true,
                district: true,
                emailVerified: true,
                twoFactorEnabled: true,
                mailRoutingBetaEnabled: true,
                lastLoginAt: true,
                createdAt: true,
                postOffice: {
                    select: { id: true, name: true, postalCode: true, slug: true },
                },
                _count: {
                    select: {
                        edits: true,
                        actionLogs: true,
                        sessions: { where: { revokedAt: null, expiresAt: { gt: now } } },
                    },
                },
            },
            orderBy: [{ createdAt: "desc" }],
            take: 200,
        });

        return NextResponse.json(
            { users, total: users.length },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("Super Admin List Users Error:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}

export async function POST(req: Request) {
    try {
        const csrf = verifySameOrigin(req);
        if (!csrf.ok) {
            return NextResponse.json({ error: csrf.error }, { status: 403 });
        }

        const auth = await requireRole(["SUPER_ADMIN"], req);
        if (!auth.ok) {
            return auth.response;
        }

        const body = await req.json();
        const parsed = adminCreateUserSchema.safeParse(body);
        if (!parsed.success) {
            return NextResponse.json(
                { error: parsed.error.issues[0]?.message || "Invalid user payload" },
                { status: 400 }
            );
        }

        const { name, email: rawEmail, password, role } = parsed.data;
        const email = rawEmail.trim().toLowerCase();

        const existingUser = await prisma.user.findFirst({
            where: { email: { equals: email, mode: "insensitive" } },
            select: { id: true },
        });
        if (existingUser) {
            return NextResponse.json({ error: "User already exists with this email" }, { status: 400 });
        }

        const passwordHash = await bcrypt.hash(password, 10);

        const newUser = await prisma.user.create({
            data: {
                name,
                email,
                passwordHash,
                role,
                status: "ACTIVE",
                emailVerified: new Date(),
            },
            select: {
                id: true,
                name: true,
                email: true,
                role: true,
                status: true,
                emailVerified: true,
                twoFactorEnabled: true,
                mailRoutingBetaEnabled: true,
                createdAt: true,
            },
        });

        await prisma.actionLog.create({
            data: {
                userId: auth.user.id,
                action: "CREATED_USER",
                details: JSON.stringify({ targetUserId: newUser.id, role: newUser.role }),
            },
        });

        return NextResponse.json({ success: true, user: newUser }, { headers: { "Cache-Control": "no-store" } });
    } catch (error) {
        console.error("Super Admin Create User Error:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}
