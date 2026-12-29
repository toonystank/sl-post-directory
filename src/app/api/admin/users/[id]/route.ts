import { NextResponse } from "next/server";
import { revalidatePath } from "next/cache";
import { requireRole } from "@/lib/auth-guard";
import { verifySameOrigin } from "@/lib/csrf";
import { prisma } from "@/lib/prisma";
import { adminUpdateRoleSchema } from "@/lib/validations";
import { revokeAllUserSessions } from "@/lib/mobile-auth";

export async function PUT(req: Request, { params }: { params: Promise<{ id: string }> }) {
    try {
        const csrf = verifySameOrigin(req);
        if (!csrf.ok) {
            return NextResponse.json({ error: csrf.error }, { status: 403 });
        }

        const { id } = await params;
        const auth = await requireRole(["SUPER_ADMIN"], req);
        if (!auth.ok) {
            return auth.response;
        }

        const body = await req.json();
        const parsed = adminUpdateRoleSchema.safeParse(body);
        if (!parsed.success) {
            return NextResponse.json(
                { error: parsed.error.issues[0]?.message || "Invalid update payload" },
                { status: 400 }
            );
        }
        const { role, status, mailRoutingBetaEnabled, revokeSessions } = parsed.data;

        const targetUser = await prisma.user.findUnique({
            where: { id },
            select: { id: true, role: true, status: true, mailRoutingBetaEnabled: true },
        });
        if (!targetUser) {
            return NextResponse.json({ error: "User not found" }, { status: 404 });
        }

        if (role !== undefined && role !== targetUser.role && targetUser.id === auth.user.id) {
            return NextResponse.json({ error: "Cannot modify your own active role." }, { status: 400 });
        }
        if (status === "SUSPENDED" && targetUser.id === auth.user.id) {
            return NextResponse.json({ error: "Cannot suspend your own account." }, { status: 400 });
        }

        const updateData: { role?: string; status?: string; mailRoutingBetaEnabled?: boolean } = {};
        if (role !== undefined) updateData.role = role;
        if (status !== undefined) updateData.status = status;
        if (mailRoutingBetaEnabled !== undefined) {
            updateData.mailRoutingBetaEnabled = mailRoutingBetaEnabled;
        }

        const updatedUser =
            Object.keys(updateData).length > 0
                ? await prisma.user.update({
                      where: { id },
                      data: updateData,
                      select: {
                          id: true,
                          name: true,
                          email: true,
                          role: true,
                          status: true,
                          mailRoutingBetaEnabled: true,
                      },
                  })
                : await prisma.user.findUnique({
                      where: { id },
                      select: {
                          id: true,
                          name: true,
                          email: true,
                          role: true,
                          status: true,
                          mailRoutingBetaEnabled: true,
                      },
                  });

        let revokedCount = 0;
        if (revokeSessions || status === "SUSPENDED") {
            revokedCount = await revokeAllUserSessions(id);
        }

        const logs: Promise<unknown>[] = [];
        if (role !== undefined && role !== targetUser.role) {
            logs.push(
                prisma.actionLog.create({
                    data: {
                        userId: auth.user.id,
                        action: "UPDATED_USER_ROLE",
                        details: JSON.stringify({
                            targetUserId: id,
                            previousRole: targetUser.role,
                            newRole: role,
                        }),
                    },
                })
            );
        }
        if (status !== undefined && status !== targetUser.status) {
            logs.push(
                prisma.actionLog.create({
                    data: {
                        userId: auth.user.id,
                        action: status === "SUSPENDED" ? "SUSPENDED_USER" : "REACTIVATED_USER",
                        details: JSON.stringify({
                            targetUserId: id,
                            previousStatus: targetUser.status,
                            newStatus: status,
                            revokedSessions: revokedCount,
                        }),
                    },
                })
            );
        }
        if (revokeSessions && status !== "SUSPENDED") {
            logs.push(
                prisma.actionLog.create({
                    data: {
                        userId: auth.user.id,
                        action: "ADMIN_REVOKED_SESSIONS",
                        details: JSON.stringify({ targetUserId: id, revokedCount }),
                    },
                })
            );
        }
        if (
            mailRoutingBetaEnabled !== undefined &&
            mailRoutingBetaEnabled !== targetUser.mailRoutingBetaEnabled
        ) {
            logs.push(
                prisma.actionLog.create({
                    data: {
                        userId: auth.user.id,
                        action: "UPDATED_USER_BETA_FEATURES",
                        details: JSON.stringify({
                            targetUserId: id,
                            mailRoutingBetaEnabled,
                        }),
                    },
                })
            );
        }
        if (logs.length > 0) {
            await Promise.all(logs);
        }

        if (mailRoutingBetaEnabled !== undefined) {
            revalidatePath("/routing");
        }

        return NextResponse.json(
            { success: true, user: updatedUser, revokedSessions: revokedCount },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error: unknown) {
        console.error("Super Admin Edit User Error:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}

export async function DELETE(req: Request, { params }: { params: Promise<{ id: string }> }) {
    try {
        const csrf = verifySameOrigin(req);
        if (!csrf.ok) {
            return NextResponse.json({ error: csrf.error }, { status: 403 });
        }

        const { id } = await params;
        const auth = await requireRole(["SUPER_ADMIN"], req);
        if (!auth.ok) {
            return auth.response;
        }

        const targetUser = await prisma.user.findUnique({ where: { id }, select: { id: true } });
        if (!targetUser) {
            return NextResponse.json({ error: "User not found" }, { status: 404 });
        }
        if (targetUser.id === auth.user.id) {
            return NextResponse.json({ error: "Cannot delete your own account." }, { status: 400 });
        }

        await prisma.$transaction(async (tx) => {
            await tx.actionLog.deleteMany({ where: { userId: id } });
            await tx.editRequest.deleteMany({ where: { requestedById: id } });
            await tx.user.delete({ where: { id } });
            await tx.actionLog.create({
                data: {
                    userId: auth.user.id,
                    action: "DELETED_USER",
                    details: JSON.stringify({ targetUserId: id }),
                },
            });
        });

        return NextResponse.json({ success: true }, { headers: { "Cache-Control": "no-store" } });
    } catch (error: unknown) {
        console.error("Super Admin Delete User Error:", error);
        return NextResponse.json({ error: "Internal Server Error" }, { status: 500 });
    }
}
