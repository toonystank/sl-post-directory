import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import {
    ShieldCheck,
    Edit3,
    CheckCircle2,
    XCircle,
    Clock,
    AlertCircle,
    Building2,
    ArrowRight,
    Bookmark,
    Award,
} from "lucide-react";
import { Link } from "@/navigation";
import { computeContributorProfile } from "@/lib/contributor-tiers";

interface ContributorDashboardProps {
    userId: string;
    userName: string;
}

export default async function ContributorDashboard({
    userId,
    userName,
}: ContributorDashboardProps) {
    const [myEdits, bookmarksCount, userInfo] = hasDatabaseUrl
        ? await Promise.all([
              prisma.editRequest.findMany({
                  where: { requestedById: userId },
                  include: {
                      postOffice: {
                          select: { name: true, slug: true, postalCode: true, fields: true },
                      },
                  },
                  orderBy: { createdAt: "desc" },
              }),
              prisma.userBookmark.count({ where: { userId } }),
              prisma.user.findUnique({
                  where: { id: userId },
                  select: { twoFactorEnabled: true, emailVerified: true, role: true },
              }),
          ])
        : [[], 0, null];

    const pendingEdits = myEdits.filter(
        (edit) => edit.status === "PENDING" || edit.status === "MORE_INFO"
    );
    const approvedEdits = myEdits.filter((edit) => edit.status === "APPROVED");
    const rejectedEdits = myEdits.filter((edit) => edit.status === "REJECTED");

    const reputation = computeContributorProfile({
        approvedEdits: approvedEdits.length,
        rejectedEdits: rejectedEdits.length,
        pendingEdits: pendingEdits.length,
        totalEdits: myEdits.length,
        bookmarksCount,
        twoFactorEnabled: Boolean(userInfo?.twoFactorEnabled),
        emailVerified: Boolean(userInfo?.emailVerified),
        role: userInfo?.role || "CONTRIBUTOR",
    });

    return (
        <div className="space-y-6">
            <header className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
                <div>
                    <span className="inline-flex items-center gap-1.5 rounded-full border border-primary/25 bg-primary/8 px-2.5 py-0.5 font-mono text-[10px] font-bold uppercase tracking-wider text-primary">
                        Level {reputation.level} · {reputation.tier}
                    </span>
                    <h1 className="font-heading text-2xl sm:text-3xl font-extrabold tracking-tight mt-2">
                        {userName}
                    </h1>
                    <p className="text-sm text-muted-foreground mt-0.5">
                        Track your directory updates, saved locations, and contributor badges.
                    </p>
                </div>
                <div className="flex flex-wrap items-center gap-2">
                    <Link
                        href="/dashboard/profile"
                        className="inline-flex h-10 items-center gap-2 rounded-xl border border-border bg-card px-4 text-xs font-bold text-foreground hover:bg-muted transition-colors"
                    >
                        <Bookmark className="h-4 w-4 text-primary" />
                        <span>Profile &amp; Saved ({bookmarksCount})</span>
                    </Link>
                    <Link
                        href="/dashboard/offices"
                        className="inline-flex h-10 items-center gap-2 rounded-xl bg-primary px-4 text-xs font-bold text-primary-foreground hover:bg-primary/90 transition-colors shadow-sm"
                    >
                        <Building2 className="h-4 w-4" aria-hidden="true" />
                        <span>Find Office to Edit</span>
                        <ArrowRight className="h-4 w-4" aria-hidden="true" />
                    </Link>
                </div>
            </header>

            {/* Stats Grid */}
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3.5">
                <div className="rounded-2xl border border-border bg-card p-4 shadow-xs">
                    <p className="text-xs font-semibold text-muted-foreground">Total Edits</p>
                    <p className="font-heading text-2xl sm:text-3xl font-extrabold mt-1">
                        {myEdits.length}
                    </p>
                </div>
                <div className="rounded-2xl border border-border bg-card p-4 shadow-xs">
                    <p className="text-xs font-semibold text-muted-foreground">Approved</p>
                    <p className="font-heading text-2xl sm:text-3xl font-extrabold text-emerald-700 dark:text-emerald-400 mt-1">
                        {approvedEdits.length}
                    </p>
                </div>
                <div className="rounded-2xl border border-border bg-card p-4 shadow-xs">
                    <p className="text-xs font-semibold text-muted-foreground">Pending Review</p>
                    <p className="font-heading text-2xl sm:text-3xl font-extrabold text-primary mt-1">
                        {pendingEdits.length}
                    </p>
                </div>
                <div className="rounded-2xl border border-border bg-card p-4 shadow-xs">
                    <p className="text-xs font-semibold text-muted-foreground flex items-center gap-1">
                        <Award className="h-3.5 w-3.5 text-[#B88200] dark:text-[#F5B700]" />
                        <span>Contributor XP</span>
                    </p>
                    <p className="font-heading text-2xl sm:text-3xl font-extrabold mt-1">
                        {reputation.xp}
                    </p>
                </div>
            </div>

            <section className="space-y-3">
                <h2 className="font-heading text-lg font-extrabold flex items-center gap-2">
                    <Edit3 className="w-4 h-4 text-primary" aria-hidden="true" />
                    <span>Your Contribution History</span>
                </h2>

                {myEdits.length === 0 ? (
                    <div className="p-10 text-center bg-card border border-dashed border-border rounded-2xl flex flex-col items-center">
                        <Edit3 className="w-10 h-10 text-muted-foreground mb-3 opacity-40" />
                        <h3 className="font-heading text-lg font-extrabold text-foreground">
                            No contributions yet
                        </h3>
                        <p className="text-sm text-muted-foreground mt-1 max-w-sm">
                            Search the directory and suggest updates for any post office to help
                            keep hours, GPS pins, and phone numbers accurate.
                        </p>
                        <Link
                            href="/dashboard/offices"
                            className="mt-4 inline-flex h-10 items-center gap-2 rounded-xl bg-primary px-4 text-xs font-bold text-primary-foreground"
                        >
                            <span>Browse Offices</span>
                            <ArrowRight className="h-4 w-4" aria-hidden="true" />
                        </Link>
                    </div>
                ) : (
                    <div className="space-y-3">
                        {myEdits.map((edit) => {
                            let parsedName = "New Post Office";
                            let parsedCode = "N/A";
                            try {
                                const parsed = JSON.parse(edit.changes) as {
                                    name?: string;
                                    postalCode?: string;
                                };
                                if (parsed.name) parsedName = parsed.name;
                                if (parsed.postalCode) parsedCode = parsed.postalCode;
                            } catch {
                                // ignore parse error
                            }

                            return (
                                <article
                                    key={edit.id}
                                    className="rounded-2xl border border-border bg-card p-4 sm:p-5 space-y-3 shadow-xs"
                                >
                                    <div className="flex flex-wrap items-center justify-between gap-2">
                                        <span className="font-mono text-xs text-muted-foreground">
                                            {new Date(edit.createdAt).toLocaleDateString()}
                                        </span>
                                        {edit.status === "APPROVED" && (
                                            <span className="inline-flex items-center gap-1 rounded-full bg-emerald-500/15 px-2.5 py-0.5 font-mono text-[11px] font-bold text-emerald-700 dark:text-emerald-400">
                                                <CheckCircle2 className="w-3.5 h-3.5" /> Approved
                                            </span>
                                        )}
                                        {edit.status === "PENDING" && (
                                            <span className="inline-flex items-center gap-1 rounded-full bg-primary/10 px-2.5 py-0.5 font-mono text-[11px] font-bold text-primary">
                                                <Clock className="w-3.5 h-3.5" /> Pending Review
                                            </span>
                                        )}
                                        {edit.status === "MORE_INFO" && (
                                            <span className="inline-flex items-center gap-1 rounded-full bg-amber-500/15 px-2.5 py-0.5 font-mono text-[11px] font-bold text-amber-800 dark:text-amber-300">
                                                <AlertCircle className="w-3.5 h-3.5" /> More Info
                                                Needed
                                            </span>
                                        )}
                                        {edit.status === "REJECTED" && (
                                            <span className="inline-flex items-center gap-1 rounded-full bg-destructive/15 px-2.5 py-0.5 font-mono text-[11px] font-bold text-destructive">
                                                <XCircle className="w-3.5 h-3.5" /> Declined
                                            </span>
                                        )}
                                    </div>

                                    <div>
                                        <div className="flex flex-wrap items-center gap-2">
                                            <h3 className="font-heading text-base font-extrabold">
                                                {edit.postOffice?.name || parsedName}
                                            </h3>
                                            <span className="font-mono text-[10px] font-bold uppercase px-1.5 py-0.5 rounded bg-muted">
                                                {edit.type || "EDIT"}
                                            </span>
                                        </div>
                                        <p className="font-mono text-xs text-muted-foreground mt-0.5">
                                            Postal Code: {edit.postOffice?.postalCode || parsedCode}
                                        </p>
                                    </div>

                                    {edit.moderatorNote && (
                                        <div className="rounded-xl border border-amber-600/30 bg-amber-500/10 px-3.5 py-2.5 text-xs">
                                            <strong className="text-foreground">
                                                Moderator Feedback:{" "}
                                            </strong>
                                            <span className="text-muted-foreground">
                                                {edit.moderatorNote}
                                            </span>
                                        </div>
                                    )}

                                    <div className="rounded-xl border border-border bg-background p-3">
                                        <RenderChanges edit={edit} />
                                    </div>
                                </article>
                            );
                        })}
                    </div>
                )}
            </section>
        </div>
    );
}

interface RenderableEditItem {
    changes: string;
    type?: string;
    reason?: string | null;
    postOffice?: {
        name?: string;
        postalCode?: string;
        fields: Array<{ name: string; value: string }>;
    } | null;
}

function RenderChanges({ edit }: { edit: RenderableEditItem }) {
    const changesJson = edit.changes;
    const type = edit.type || "EDIT";
    const reason = edit.reason;
    const currentOffice: {
        name?: string;
        postalCode?: string;
        fields: Array<{ name: string; value: string }>;
    } = edit.postOffice || { fields: [] };

    if (type === "REMOVAL") {
        return (
            <div className="p-3 bg-destructive/10 text-destructive rounded-lg border border-destructive/20 text-sm">
                <span className="font-bold flex items-center gap-2 mb-1">
                    <ShieldCheck className="w-4 h-4" /> Removal reason:
                </span>
                {reason || "No reason provided."}
            </div>
        );
    }

    try {
        const changes = JSON.parse(changesJson || "{}") as {
            name?: string;
            postalCode?: string;
            fields?: Array<{ name: string; value: string }>;
        };

        if (type === "ADD") {
            return (
                <div className="space-y-2 text-sm">
                    {reason && (
                        <p className="text-xs text-muted-foreground border-b border-border pb-2">
                            <strong className="text-foreground">Notes:</strong> {reason}
                        </p>
                    )}
                    <div className="flex items-center gap-3">
                        <span className="font-mono text-xs text-muted-foreground w-24 shrink-0">
                            Name
                        </span>
                        <span className="text-emerald-700 dark:text-emerald-400 font-semibold">
                            + {changes.name}
                        </span>
                    </div>
                    <div className="flex items-center gap-3">
                        <span className="font-mono text-xs text-muted-foreground w-24 shrink-0">
                            Postal Code
                        </span>
                        <span className="text-emerald-700 dark:text-emerald-400 font-semibold">
                            + {changes.postalCode}
                        </span>
                    </div>
                    {changes.fields?.map((f, i) => (
                        <div key={i} className="flex items-center gap-3">
                            <span className="font-mono text-xs text-muted-foreground w-24 shrink-0 truncate">
                                {f.name}
                            </span>
                            <span className="text-emerald-700 dark:text-emerald-400 font-semibold">
                                + {f.value}
                            </span>
                        </div>
                    ))}
                </div>
            );
        }

        const currentFieldMap = new Map(currentOffice.fields?.map((f) => [f.name, f.value]) || []);

        return (
            <div className="space-y-2 text-sm">
                {changes.name && (
                    <div className="flex flex-wrap items-center gap-2">
                        <span className="font-mono text-xs text-muted-foreground w-24 shrink-0">
                            Name
                        </span>
                        <span className="line-through text-muted-foreground">
                            {currentOffice.name}
                        </span>
                        <span>&rarr;</span>
                        <span className="text-emerald-700 dark:text-emerald-400 font-semibold">
                            {changes.name}
                        </span>
                    </div>
                )}
                {changes.postalCode && (
                    <div className="flex flex-wrap items-center gap-2">
                        <span className="font-mono text-xs text-muted-foreground w-24 shrink-0">
                            Postcode
                        </span>
                        <span className="line-through text-muted-foreground">
                            {currentOffice.postalCode}
                        </span>
                        <span>&rarr;</span>
                        <span className="text-emerald-700 dark:text-emerald-400 font-semibold">
                            {changes.postalCode}
                        </span>
                    </div>
                )}
                {changes.fields?.map((f, i) => {
                    const currentValue = currentFieldMap.get(f.name);
                    const isNew = currentValue === undefined;
                    const isChanged = !isNew && currentValue !== f.value;

                    return (
                        <div key={i} className="flex flex-wrap items-center gap-2">
                            <span className="font-mono text-xs text-muted-foreground w-24 shrink-0 truncate">
                                {f.name}
                            </span>
                            {isNew ? (
                                <span className="text-emerald-700 dark:text-emerald-400 font-semibold">
                                    + {f.value}
                                </span>
                            ) : isChanged ? (
                                <>
                                    <span className="line-through text-muted-foreground">
                                        {currentValue}
                                    </span>
                                    <span>&rarr;</span>
                                    <span className="text-emerald-700 dark:text-emerald-400 font-semibold">
                                        {f.value}
                                    </span>
                                </>
                            ) : (
                                <span className="text-muted-foreground italic">{f.value}</span>
                            )}
                        </div>
                    );
                })}
            </div>
        );
    } catch {
        return <p className="text-sm text-muted-foreground italic">Could not parse changes.</p>;
    }
}
