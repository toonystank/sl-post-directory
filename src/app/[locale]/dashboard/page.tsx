import { redirect } from "next/navigation";
import { getServerSession } from "next-auth";
import { authOptions } from "@/app/api/auth/[...nextauth]/options";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { Link } from "@/navigation";
import {
    Building2,
    MapPin,
    FileText,
    PlusCircle,
    ShieldCheck,
    Calculator,
    Users,
    ArrowRight,
    Clock,
    Star,
    LocateFixed,
    CheckCircle2,
    Activity,
} from "lucide-react";
import ContributorDashboard from "./ContributorDashboard";

interface SessionUser {
    id?: string;
    name?: string | null;
    email?: string | null;
    role?: string;
}

const CATEGORY_PILL: Record<string, string> = {
    ALERT: "bg-primary text-primary-foreground border-primary",
    TARIFF: "bg-[#F5B700]/20 text-[#6B4A00] dark:text-[#F5B700] border-[#F5B700]/40",
    NEWS: "bg-muted text-foreground border-border",
    GUIDE: "bg-muted text-muted-foreground border-border",
};

export default async function AdminDashboard() {
    const session = await getServerSession(authOptions);
    const user = session?.user as SessionUser | undefined;

    if (!session || !user?.id || !user?.email || !user?.role) {
        redirect("/login");
    }

    if (user.role === "CONTRIBUTOR") {
        return <ContributorDashboard userId={user.id} userName={user.name || "Contributor"} />;
    }

    const role = user.role;
    if (!["ADMIN", "SUPER_ADMIN", "MODERATOR"].includes(role)) {
        redirect("/login");
    }

    const isAdminPlus = role === "ADMIN" || role === "SUPER_ADMIN";
    const isSuperAdmin = role === "SUPER_ADMIN";

    let totalOffices = 0;
    let needsPinCount = 0;
    let totalPlaces = 0;
    let indexablePlaces = 0;
    let pendingEdits = 0;
    let pendingPhotos = 0;
    let pendingReviews = 0;
    let publishedNews = 0;
    let totalUsers = 0;
    let twoFactorCount = 0;
    let activeSessionsCount = 0;

    let priorityEdits: Array<{
        id: string;
        type: string;
        status: string;
        createdAt: Date;
        changes: string;
        postOffice: { name: string; postalCode: string } | null;
        requestedBy: { name: string };
    }> = [];

    let recentUpdates: Array<{
        id: string;
        slug: string;
        title: string;
        category: string;
        featured: boolean;
        published: boolean;
        date: Date;
        readingTime: number;
    }> = [];

    let recentActivity: Array<{
        id: string;
        action: string;
        details: string;
        createdAt: Date;
        user: { name: string };
    }> = [];

    if (hasDatabaseUrl) {
        const now = new Date();
        const [
            officeCount,
            approxCount,
            placesCount,
            tier1Count,
            editsCount,
            photosCount,
            reviewsCount,
            newsCount,
            usersCount,
            twoFaCount,
            sessionsCount,
            topEdits,
            topNews,
            topLogs,
        ] = await Promise.all([
            prisma.postOffice.count(),
            prisma.postOffice.count({
                where: {
                    OR: [
                        { latitude: null },
                        { longitude: null },
                        { coordPrecision: { in: ["APPROX_CONTROLLING", "MISSING"] } },
                    ],
                },
            }),
            prisma.place.count(),
            prisma.place.count({ where: { indexable: true } }),
            prisma.editRequest.count({ where: { status: { in: ["PENDING", "MORE_INFO"] } } }),
            prisma.communityPhoto.count({ where: { status: "PENDING" } }),
            prisma.review.count({ where: { status: "PENDING" } }),
            prisma.blogPost.count({ where: { published: true } }),
            prisma.user.count(),
            prisma.user.count({ where: { twoFactorEnabled: true } }),
            prisma.userSession.count({ where: { revokedAt: null, expiresAt: { gt: now } } }),
            prisma.editRequest.findMany({
                where: { status: { in: ["PENDING", "MORE_INFO"] } },
                select: {
                    id: true,
                    type: true,
                    status: true,
                    createdAt: true,
                    changes: true,
                    postOffice: { select: { name: true, postalCode: true } },
                    requestedBy: { select: { name: true } },
                },
                orderBy: { createdAt: "desc" },
                take: 5,
            }),
            prisma.blogPost.findMany({
                select: {
                    id: true,
                    slug: true,
                    title: true,
                    category: true,
                    featured: true,
                    published: true,
                    date: true,
                    readingTime: true,
                },
                orderBy: [{ featured: "desc" }, { date: "desc" }],
                take: 4,
            }),
            prisma.actionLog.findMany({
                select: {
                    id: true,
                    action: true,
                    details: true,
                    createdAt: true,
                    user: { select: { name: true } },
                },
                orderBy: { createdAt: "desc" },
                take: 5,
            }),
        ]);

        totalOffices = officeCount;
        needsPinCount = approxCount;
        totalPlaces = placesCount;
        indexablePlaces = tier1Count;
        pendingEdits = editsCount;
        pendingPhotos = photosCount;
        pendingReviews = reviewsCount;
        publishedNews = newsCount;
        totalUsers = usersCount;
        twoFactorCount = twoFaCount;
        activeSessionsCount = sessionsCount;
        priorityEdits = topEdits;
        recentUpdates = topNews;
        recentActivity = topLogs;
    }

    const verifiedGpsCount = Math.max(0, totalOffices - needsPinCount);
    const gpsCoveragePct =
        totalOffices > 0 ? Math.round((verifiedGpsCount / totalOffices) * 1000) / 10 : 0;
    const totalQueue = pendingEdits + pendingPhotos + pendingReviews;
    const twoFaPct = totalUsers > 0 ? Math.round((twoFactorCount / totalUsers) * 100) : 0;

    return (
        <div className="space-y-6">
            {/* Mission Control Header */}
            <header className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
                <div>
                    <span className="inline-flex items-center gap-1.5 rounded-full border border-primary/25 bg-primary/8 px-2.5 py-0.5 font-mono text-[10px] font-bold uppercase tracking-wider text-primary">
                        Postal Control Desk · {role.replace("_", " ")}
                    </span>
                    <h1 className="font-heading text-2xl sm:text-3xl font-extrabold tracking-tight text-foreground mt-2">
                        Welcome back, {user.name?.split(" ")[0] || "Admin"}
                    </h1>
                    <p className="text-sm text-muted-foreground mt-0.5">
                        Live network coverage, pending moderation triage, and directory health.
                    </p>
                </div>
                <div className="flex flex-wrap items-center gap-2">
                    <Link
                        href="/dashboard/offices?filter=approx_gps"
                        className="inline-flex h-10 items-center gap-2 rounded-xl border border-border bg-card px-3.5 text-xs font-bold text-foreground hover:bg-muted transition-colors shadow-xs"
                    >
                        <LocateFixed className="h-4 w-4 text-primary" aria-hidden="true" />
                        <span>Pin GPS ({needsPinCount})</span>
                    </Link>
                    <Link
                        href="/dashboard/news/new"
                        className="inline-flex h-10 items-center gap-2 rounded-xl bg-primary px-4 text-xs font-bold text-primary-foreground hover:bg-primary/90 transition-colors shadow-sm"
                    >
                        <FileText className="h-4 w-4" aria-hidden="true" />
                        <span>New Dispatch</span>
                    </Link>
                    {isAdminPlus && (
                        <Link
                            href="/dashboard/add"
                            className="inline-flex h-10 items-center gap-2 rounded-xl bg-[#F5B700] px-4 text-xs font-extrabold text-[#1E1915] hover:bg-[#F5B700]/90 transition-colors shadow-sm"
                        >
                            <PlusCircle className="h-4 w-4" aria-hidden="true" />
                            <span>Add Office</span>
                        </Link>
                    )}
                </div>
            </header>

            {/* Mission Control 4-Column KPI Grid */}
            <section
                aria-label="Mission control metrics"
                className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4"
            >
                {/* Offices + GPS Progress */}
                <Link
                    href="/dashboard/offices"
                    className="group rounded-2xl border border-border bg-card p-5 shadow-xs hover:border-foreground/30 hover:shadow-sm transition-all flex flex-col justify-between"
                >
                    <div className="flex items-center justify-between">
                        <span className="text-xs font-semibold text-muted-foreground">
                            Post Offices &amp; GPS
                        </span>
                        <span className="h-8 w-8 rounded-xl bg-primary/10 text-primary flex items-center justify-center">
                            <Building2 className="h-4 w-4" />
                        </span>
                    </div>
                    <div className="mt-3">
                        <p className="font-heading text-3xl font-extrabold tracking-tight">
                            {totalOffices.toLocaleString()}
                        </p>
                        <div className="mt-2.5 flex items-center justify-between text-[11px] font-mono">
                            <span className="text-emerald-700 dark:text-emerald-400 font-bold">
                                {gpsCoveragePct}% GPS pinned
                            </span>
                            <span className="text-muted-foreground">{needsPinCount} left</span>
                        </div>
                        <div className="mt-1.5 h-1.5 w-full rounded-full bg-muted overflow-hidden">
                            <div
                                className="h-full rounded-full bg-emerald-600 transition-all"
                                style={{ width: `${Math.min(100, gpsCoveragePct)}%` }}
                            />
                        </div>
                    </div>
                </Link>

                {/* 66.5k Places & Villages */}
                <Link
                    href="/dashboard/places"
                    className="group rounded-2xl border border-border bg-card p-5 shadow-xs hover:border-foreground/30 hover:shadow-sm transition-all flex flex-col justify-between"
                >
                    <div className="flex items-center justify-between">
                        <span className="text-xs font-semibold text-muted-foreground">
                            Villages &amp; Localities
                        </span>
                        <span className="h-8 w-8 rounded-xl bg-[#F5B700]/20 text-[#7A5400] dark:text-[#F5B700] flex items-center justify-center">
                            <MapPin className="h-4 w-4" />
                        </span>
                    </div>
                    <div className="mt-3">
                        <p className="font-heading text-3xl font-extrabold tracking-tight">
                            {totalPlaces.toLocaleString()}
                        </p>
                        <p className="mt-2 text-xs text-muted-foreground">
                            <strong className="text-foreground">{indexablePlaces.toLocaleString()}</strong>{" "}
                            Tier-1 indexed hubs
                        </p>
                        <p className="mt-0.5 text-[11px] font-semibold text-primary group-hover:underline">
                            Open Places Manager &rarr;
                        </p>
                    </div>
                </Link>

                {/* Moderation Queue */}
                <Link
                    href="/dashboard/queue"
                    className="group rounded-2xl border border-border bg-card p-5 shadow-xs hover:border-foreground/30 hover:shadow-sm transition-all flex flex-col justify-between"
                >
                    <div className="flex items-center justify-between">
                        <span className="text-xs font-semibold text-muted-foreground">
                            Moderation Queue
                        </span>
                        <span className="h-8 w-8 rounded-xl bg-primary/10 text-primary flex items-center justify-center">
                            <ShieldCheck className="h-4 w-4" />
                        </span>
                    </div>
                    <div className="mt-3">
                        <p className="font-heading text-3xl font-extrabold tracking-tight text-primary">
                            {totalQueue}
                        </p>
                        <div className="mt-2 flex flex-wrap items-center gap-1.5 font-mono text-[10.5px] text-muted-foreground">
                            <span className="rounded bg-muted px-1.5 py-0.5 text-foreground font-semibold">
                                {pendingEdits} edits
                            </span>
                            <span className="rounded bg-muted px-1.5 py-0.5">
                                {pendingPhotos} photos
                            </span>
                            <span className="rounded bg-muted px-1.5 py-0.5">
                                {pendingReviews} reviews
                            </span>
                        </div>
                    </div>
                </Link>

                {/* Accounts & Security */}
                <Link
                    href={isSuperAdmin ? "/dashboard/users" : "/dashboard/profile"}
                    className="group rounded-2xl border border-border bg-card p-5 shadow-xs hover:border-foreground/30 hover:shadow-sm transition-all flex flex-col justify-between"
                >
                    <div className="flex items-center justify-between">
                        <span className="text-xs font-semibold text-muted-foreground">
                            Accounts &amp; Sessions
                        </span>
                        <span className="h-8 w-8 rounded-xl bg-emerald-500/15 text-emerald-700 dark:text-emerald-400 flex items-center justify-center">
                            <Users className="h-4 w-4" />
                        </span>
                    </div>
                    <div className="mt-3">
                        <p className="font-heading text-3xl font-extrabold tracking-tight">
                            {totalUsers}
                        </p>
                        <p className="mt-2 text-xs text-muted-foreground">
                            <strong className="text-emerald-700 dark:text-emerald-400">
                                {twoFaPct}% 2FA
                            </strong>{" "}
                            · {activeSessionsCount} active session
                            {activeSessionsCount === 1 ? "" : "s"}
                        </p>
                        <p className="mt-0.5 text-[11px] text-muted-foreground">
                            {publishedNews} published dispatches
                        </p>
                    </div>
                </Link>
            </section>

            {/* Quick Operations Strip */}
            <section aria-label="Quick operations" className="flex gap-2 overflow-x-auto scrollbar-hide pb-1">
                <Link
                    href="/dashboard/places"
                    className="shrink-0 inline-flex h-9 items-center gap-2 rounded-xl border border-border bg-card px-3.5 text-xs font-semibold hover:bg-muted transition-colors"
                >
                    <MapPin className="h-3.5 w-3.5 text-[#B88200] dark:text-[#F5B700]" />
                    <span>Manage 66.5k Places</span>
                </Link>
                <Link
                    href="/dashboard/queue"
                    className="shrink-0 inline-flex h-9 items-center gap-2 rounded-xl border border-border bg-card px-3.5 text-xs font-semibold hover:bg-muted transition-colors"
                >
                    <ShieldCheck className="h-3.5 w-3.5 text-primary" />
                    <span>Triage Studio ({totalQueue})</span>
                </Link>
                {isAdminPlus && (
                    <Link
                        href="/dashboard/rates"
                        className="shrink-0 inline-flex h-9 items-center gap-2 rounded-xl border border-border bg-card px-3.5 text-xs font-semibold hover:bg-muted transition-colors"
                    >
                        <Calculator className="h-3.5 w-3.5 text-primary" />
                        <span>Postage Rates</span>
                    </Link>
                )}
                {isSuperAdmin && (
                    <Link
                        href="/dashboard/users"
                        className="shrink-0 inline-flex h-9 items-center gap-2 rounded-xl border border-border bg-card px-3.5 text-xs font-semibold hover:bg-muted transition-colors"
                    >
                        <Users className="h-3.5 w-3.5 text-emerald-700 dark:text-emerald-400" />
                        <span>Users &amp; RBAC</span>
                    </Link>
                )}
                <Link
                    href="/dashboard/activity"
                    className="shrink-0 inline-flex h-9 items-center gap-2 rounded-xl border border-border bg-card px-3.5 text-xs font-semibold hover:bg-muted transition-colors"
                >
                    <Clock className="h-3.5 w-3.5 text-muted-foreground" />
                    <span>Audit Trail</span>
                </Link>
            </section>

            {/* Main Operational Panels */}
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
                {/* Priority Triage */}
                <section className="rounded-2xl border border-border bg-card shadow-xs overflow-hidden">
                    <div className="flex items-center justify-between border-b border-border px-5 py-4 bg-muted/25">
                        <div>
                            <p className="font-mono text-[10px] font-bold uppercase tracking-wider text-muted-foreground">
                                Priority Triage
                            </p>
                            <h2 className="font-heading text-lg font-extrabold mt-0.5">
                                Open Edit Submissions
                            </h2>
                        </div>
                        <Link
                            href="/dashboard/queue"
                            className="inline-flex items-center gap-1 text-xs font-bold text-primary hover:underline"
                        >
                            <span>Open Studio</span>
                            <ArrowRight className="h-3.5 w-3.5" />
                        </Link>
                    </div>

                    {priorityEdits.length === 0 ? (
                        <div className="p-10 text-center">
                            <CheckCircle2 className="h-10 w-10 mx-auto text-emerald-600/60 mb-2" />
                            <p className="text-sm font-bold text-foreground">Queue is clear</p>
                            <p className="text-xs text-muted-foreground mt-1">
                                No pending community edits waiting for review.
                            </p>
                        </div>
                    ) : (
                        <div className="divide-y divide-border">
                            {priorityEdits.map((item) => {
                                let fallbackName = "New Post Office";
                                let fallbackCode = "";
                                let fieldCount = 0;
                                try {
                                    const parsed = JSON.parse(item.changes || "{}") as {
                                        name?: string;
                                        postalCode?: string;
                                        fields?: unknown[];
                                    };
                                    if (parsed.name) fallbackName = parsed.name;
                                    if (parsed.postalCode) fallbackCode = parsed.postalCode;
                                    if (Array.isArray(parsed.fields)) fieldCount = parsed.fields.length;
                                } catch {
                                    // ignore
                                }
                                const officeName = item.postOffice?.name || fallbackName;
                                const postalCode = item.postOffice?.postalCode || fallbackCode;

                                return (
                                    <Link
                                        key={item.id}
                                        href="/dashboard/queue"
                                        className="flex items-center justify-between gap-3 px-5 py-3.5 hover:bg-muted/35 transition-colors"
                                    >
                                        <div className="min-w-0">
                                            <div className="flex flex-wrap items-center gap-1.5">
                                                <span className="font-mono text-[10px] font-bold uppercase px-1.5 py-0.5 rounded bg-muted text-foreground">
                                                    {item.type}
                                                </span>
                                                {item.status === "MORE_INFO" && (
                                                    <span className="font-mono text-[10px] font-bold uppercase px-1.5 py-0.5 rounded bg-amber-500/15 text-amber-800 dark:text-amber-300">
                                                        More Info
                                                    </span>
                                                )}
                                                {postalCode && (
                                                    <span className="font-mono text-[11px] text-muted-foreground">
                                                        {postalCode}
                                                    </span>
                                                )}
                                                {fieldCount > 0 && (
                                                    <span className="text-[11px] text-muted-foreground">
                                                        · {fieldCount} field{fieldCount === 1 ? "" : "s"}
                                                    </span>
                                                )}
                                            </div>
                                            <p className="text-sm font-bold text-foreground truncate mt-1">
                                                {officeName}
                                            </p>
                                            <p className="text-xs text-muted-foreground">
                                                By {item.requestedBy.name} ·{" "}
                                                {new Date(item.createdAt).toLocaleDateString()}
                                            </p>
                                        </div>
                                        <span className="shrink-0 rounded-xl bg-primary/10 px-3 py-1.5 text-xs font-bold text-primary">
                                            Review
                                        </span>
                                    </Link>
                                );
                            })}
                        </div>
                    )}
                </section>

                {/* Newsroom Dispatches */}
                <section className="rounded-2xl border border-border bg-card shadow-xs overflow-hidden">
                    <div className="flex items-center justify-between border-b border-border px-5 py-4 bg-muted/25">
                        <div>
                            <p className="font-mono text-[10px] font-bold uppercase tracking-wider text-muted-foreground">
                                Newsroom
                            </p>
                            <h2 className="font-heading text-lg font-extrabold mt-0.5">
                                Latest Postal Dispatches
                            </h2>
                        </div>
                        <Link
                            href="/dashboard/news"
                            className="inline-flex items-center gap-1 text-xs font-bold text-primary hover:underline"
                        >
                            <span>Manage News</span>
                            <ArrowRight className="h-3.5 w-3.5" />
                        </Link>
                    </div>

                    {recentUpdates.length === 0 ? (
                        <div className="p-10 text-center">
                            <FileText className="h-10 w-10 mx-auto text-muted-foreground/40 mb-2" />
                            <p className="text-sm font-bold text-foreground">No dispatches yet</p>
                            <p className="text-xs text-muted-foreground mt-1 mb-4">
                                Publish breaking service alerts, tariff updates, or postal guides.
                            </p>
                            <Link
                                href="/dashboard/news/new"
                                className="inline-flex h-10 items-center gap-1.5 rounded-xl bg-primary px-4 text-xs font-bold text-primary-foreground"
                            >
                                <PlusCircle className="h-4 w-4" />
                                <span>Write First Dispatch</span>
                            </Link>
                        </div>
                    ) : (
                        <div className="divide-y divide-border">
                            {recentUpdates.map((post) => (
                                <Link
                                    key={post.id}
                                    href={`/dashboard/news/${post.id}`}
                                    className="flex items-center justify-between gap-3 px-5 py-3.5 hover:bg-muted/35 transition-colors"
                                >
                                    <div className="min-w-0">
                                        <div className="flex flex-wrap items-center gap-1.5">
                                            <span
                                                className={`font-mono text-[10px] font-bold uppercase px-1.5 py-0.5 rounded border ${CATEGORY_PILL[post.category] || CATEGORY_PILL.GUIDE}`}
                                            >
                                                {post.category}
                                            </span>
                                            {post.featured && (
                                                <span className="inline-flex items-center gap-0.5 font-mono text-[10px] font-bold uppercase text-primary">
                                                    <Star className="h-3 w-3 fill-current" />
                                                    Pinned
                                                </span>
                                            )}
                                            {!post.published && (
                                                <span className="font-mono text-[10px] font-bold uppercase px-1.5 py-0.5 rounded bg-muted text-muted-foreground">
                                                    Draft
                                                </span>
                                            )}
                                        </div>
                                        <p className="text-sm font-bold text-foreground truncate mt-1">
                                            {post.title}
                                        </p>
                                        <p className="font-mono text-[11px] text-muted-foreground">
                                            {new Date(post.date).toLocaleDateString()} ·{" "}
                                            {post.readingTime} min read
                                        </p>
                                    </div>
                                    <ArrowRight className="h-4 w-4 shrink-0 text-muted-foreground" />
                                </Link>
                            ))}
                        </div>
                    )}
                </section>
            </div>

            {/* Recent Audit Trail Strip */}
            {recentActivity.length > 0 && (
                <section className="rounded-2xl border border-border bg-card shadow-xs overflow-hidden">
                    <div className="flex items-center justify-between border-b border-border px-5 py-3.5 bg-muted/25">
                        <div className="flex items-center gap-2">
                            <Activity className="h-4 w-4 text-primary" />
                            <h2 className="font-heading text-base font-extrabold">
                                Recent Staff Activity
                            </h2>
                        </div>
                        <Link
                            href="/dashboard/activity"
                            className="inline-flex items-center gap-1 text-xs font-bold text-primary hover:underline"
                        >
                            <span>Full Audit Log</span>
                            <ArrowRight className="h-3.5 w-3.5" />
                        </Link>
                    </div>
                    <div className="divide-y divide-border">
                        {recentActivity.map((log) => (
                            <div
                                key={log.id}
                                className="px-5 py-2.5 flex flex-wrap items-center justify-between gap-2 text-xs"
                            >
                                <div className="flex items-center gap-2 min-w-0">
                                    <span className="font-bold text-foreground">
                                        {log.user.name}
                                    </span>
                                    <span className="rounded bg-muted px-1.5 py-0.5 font-mono text-[10px] font-bold uppercase text-muted-foreground">
                                        {log.action.replace(/_/g, " ")}
                                    </span>
                                </div>
                                <span className="font-mono text-[11px] text-muted-foreground">
                                    {new Date(log.createdAt).toLocaleString()}
                                </span>
                            </div>
                        ))}
                    </div>
                </section>
            )}
        </div>
    );
}
