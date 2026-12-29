import { redirect } from "next/navigation";
import { getServerSession } from "next-auth";
import { authOptions } from "@/app/api/auth/[...nextauth]/options";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import UserManagementTable from "./UserManagementTable";

export const dynamic = "force-dynamic";

export default async function UserManagementPage() {
    const session = await getServerSession(authOptions);
    const user = session?.user as { role?: string } | undefined;

    if (!session || user?.role !== "SUPER_ADMIN") {
        redirect("/dashboard");
    }

    const now = new Date();
    const rawUsers = hasDatabaseUrl
        ? await prisma.user.findMany({
              orderBy: [{ createdAt: "desc" }],
              take: 200,
              select: {
                  id: true,
                  name: true,
                  email: true,
                  role: true,
                  status: true,
                  district: true,
                  twoFactorEnabled: true,
                  emailVerified: true,
                  mailRoutingBetaEnabled: true,
                  lastLoginAt: true,
                  createdAt: true,
                  _count: {
                      select: {
                          edits: true,
                          sessions: { where: { revokedAt: null, expiresAt: { gt: now } } },
                      },
                  },
              },
          })
        : [];

    const users = rawUsers.map((u) => ({
        id: u.id,
        name: u.name,
        email: u.email,
        role: u.role,
        status: u.status,
        district: u.district,
        twoFactorEnabled: u.twoFactorEnabled,
        emailVerified: u.emailVerified?.toISOString() ?? null,
        mailRoutingBetaEnabled: u.mailRoutingBetaEnabled,
        lastLoginAt: u.lastLoginAt?.toISOString() ?? null,
        createdAt: u.createdAt.toISOString(),
        editsCount: u._count.edits,
        activeSessionsCount: u._count.sessions,
    }));

    return (
        <div className="space-y-5">
            <header>
                <span className="inline-flex items-center rounded-full border border-primary/25 bg-primary/8 px-2.5 py-0.5 font-mono text-[10px] font-bold uppercase tracking-wider text-primary">
                    Super Admin · RBAC
                </span>
                <h1 className="font-heading text-2xl sm:text-3xl font-extrabold tracking-tight mt-2">
                    Users, Roles &amp; Sessions
                </h1>
                <p className="text-sm text-muted-foreground mt-0.5">
                    Issue staff access, suspend compromised accounts, revoke Web &amp; Android sessions, and manage 2FA locks.
                </p>
            </header>

            <UserManagementTable initialUsers={users} />
        </div>
    );
}
