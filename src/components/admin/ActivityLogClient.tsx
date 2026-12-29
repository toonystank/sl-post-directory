"use client";

import * as React from "react";
import {
    CheckCircle2,
    XCircle,
    AlertCircle,
    Clock,
    Loader2,
    Search,
    Download,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { cn } from "@/lib/utils";

export interface ActivityLogEntry {
    id: string;
    action: string;
    details: string;
    createdAt: Date | string;
    user: {
        name: string;
        email: string;
    };
}

interface ActivityLogClientProps {
    initialLogs: ActivityLogEntry[];
    initialCursor?: string;
}

type ActionFilter = "ALL" | "EDITS" | "PLACES" | "USERS" | "MEDIA" | "SETTINGS";

export default function ActivityLogClient({
    initialLogs,
    initialCursor,
}: ActivityLogClientProps) {
    const [logs, setLogs] = React.useState<ActivityLogEntry[]>(initialLogs);
    const [cursor, setCursor] = React.useState<string | undefined>(initialCursor);
    const [loadingMore, setLoadingMore] = React.useState(false);
    const [filter, setFilter] = React.useState<ActionFilter>("ALL");
    const [searchQuery, setSearchQuery] = React.useState("");

    const filteredLogs = React.useMemo(() => {
        const q = searchQuery.trim().toLowerCase();
        return logs.filter((l) => {
            if (filter === "EDITS" && !l.action.includes("EDIT") && !l.action.includes("MORE_INFO"))
                return false;
            if (filter === "PLACES" && !l.action.includes("PLACE")) return false;
            if (
                filter === "USERS" &&
                !l.action.includes("USER") &&
                !l.action.includes("2FA") &&
                !l.action.includes("PASSWORD") &&
                !l.action.includes("SESSION") &&
                !l.action.includes("VERIFY_EMAIL")
            ) {
                return false;
            }
            if (filter === "MEDIA" && !l.action.includes("PHOTO") && !l.action.includes("REVIEW"))
                return false;
            if (
                filter === "SETTINGS" &&
                !l.action.includes("ADS") &&
                !l.action.includes("SETTINGS") &&
                !l.action.includes("BETA")
            ) {
                return false;
            }
            if (q) {
                return (
                    l.action.toLowerCase().includes(q) ||
                    l.details.toLowerCase().includes(q) ||
                    l.user.name.toLowerCase().includes(q) ||
                    l.user.email.toLowerCase().includes(q)
                );
            }
            return true;
        });
    }, [logs, filter, searchQuery]);

    const loadOlder = async () => {
        if (!cursor || loadingMore) return;
        setLoadingMore(true);
        try {
            const res = await fetch(
                `/api/admin/activity?cursor=${encodeURIComponent(cursor)}&limit=30`,
                { cache: "no-store" }
            );
            if (res.ok) {
                const data = (await res.json()) as {
                    logs: ActivityLogEntry[];
                    nextCursor?: string;
                };
                setLogs((prev) => [...prev, ...(data.logs || [])]);
                setCursor(data.nextCursor);
            }
        } finally {
            setLoadingMore(false);
        }
    };

    const exportCsv = () => {
        const escapeCell = (val: string) => `"${val.replace(/"/g, '""')}"`;
        const header = ["Timestamp", "Actor Name", "Actor Email", "Action", "Details"].join(",");
        const rows = filteredLogs.map((l) =>
            [
                new Date(l.createdAt).toISOString(),
                l.user.name,
                l.user.email,
                l.action,
                l.details,
            ]
                .map(escapeCell)
                .join(",")
        );
        const blob = new Blob([[header, ...rows].join("\n")], {
            type: "text/csv;charset=utf-8;",
        });
        const url = URL.createObjectURL(blob);
        const a = document.createElement("a");
        a.href = url;
        a.download = `lanka-post-audit-${new Date().toISOString().slice(0, 10)}.csv`;
        a.click();
        URL.revokeObjectURL(url);
    };

    return (
        <div className="space-y-4">
            <div className="rounded-2xl border border-border bg-card p-4 shadow-xs space-y-3">
                <div className="flex flex-col sm:flex-row gap-3">
                    <div className="relative flex-1">
                        <Search className="w-4 h-4 text-muted-foreground absolute left-3.5 top-3.5" />
                        <Input
                            value={searchQuery}
                            onChange={(e) => setSearchQuery(e.target.value)}
                            placeholder="Filter by staff member, action, office, or place..."
                            className="pl-10 h-11 rounded-xl bg-background"
                        />
                    </div>
                    <Button
                        type="button"
                        variant="outline"
                        onClick={exportCsv}
                        disabled={filteredLogs.length === 0}
                        className="h-11 rounded-xl font-bold gap-2 shrink-0"
                    >
                        <Download className="w-4 h-4" />
                        <span>Export CSV</span>
                    </Button>
                </div>

                <div className="flex gap-1.5 overflow-x-auto scrollbar-hide">
                    {(
                        [
                            { id: "ALL", label: "All Actions" },
                            { id: "EDITS", label: "Edits" },
                            { id: "PLACES", label: "Places" },
                            { id: "USERS", label: "Users & Security" },
                            { id: "MEDIA", label: "Photos & Reviews" },
                            { id: "SETTINGS", label: "System & Flags" },
                        ] as Array<{ id: ActionFilter; label: string }>
                    ).map((chip) => (
                        <button
                            key={chip.id}
                            type="button"
                            onClick={() => setFilter(chip.id)}
                            className={cn(
                                "shrink-0 rounded-xl px-3 py-1.5 text-xs font-semibold whitespace-nowrap transition-colors",
                                filter === chip.id
                                    ? "bg-primary text-primary-foreground"
                                    : "bg-muted text-muted-foreground hover:text-foreground"
                            )}
                        >
                            {chip.label}
                        </button>
                    ))}
                </div>
            </div>

            {filteredLogs.length === 0 ? (
                <div className="rounded-2xl border border-dashed border-border bg-card p-10 text-center text-muted-foreground">
                    <Clock className="h-10 w-10 mx-auto mb-2 opacity-30" />
                    <p className="text-sm font-bold text-foreground">No matching audit logs</p>
                </div>
            ) : (
                <div className="rounded-2xl border border-border bg-card shadow-xs divide-y divide-border overflow-hidden">
                    {filteredLogs.map((log) => {
                        let parsedDetails: Record<string, unknown> = {};
                        try {
                            parsedDetails = JSON.parse(log.details) as Record<string, unknown>;
                        } catch {
                            // ignore
                        }

                        const isApproved =
                            log.action.includes("APPROVED") ||
                            log.action.includes("REACTIVATED") ||
                            log.action.includes("CREATED") ||
                            log.action.includes("VERIFY");
                        const isRejected =
                            log.action.includes("REJECTED") ||
                            log.action.includes("DELETED") ||
                            log.action.includes("SUSPENDED") ||
                            log.action.includes("REVOKED");

                        const targetLabel =
                            (parsedDetails.postOfficeName as string | undefined) ||
                            (parsedDetails.name as string | undefined) ||
                            (parsedDetails.slug as string | undefined) ||
                            (parsedDetails.targetUserId
                                ? `User ${String(parsedDetails.targetUserId).slice(0, 8)}...`
                                : "Directory / System");

                        return (
                            <article
                                key={log.id}
                                className="px-4 sm:px-5 py-3.5 flex flex-col sm:flex-row sm:items-center justify-between gap-2.5 hover:bg-muted/25 transition-colors"
                            >
                                <div className="flex items-start gap-3 min-w-0">
                                    <span
                                        className={cn(
                                            "mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-xl",
                                            isApproved
                                                ? "bg-emerald-500/15 text-emerald-700 dark:text-emerald-400"
                                                : isRejected
                                                  ? "bg-destructive/15 text-destructive"
                                                  : "bg-amber-500/15 text-amber-800 dark:text-amber-300"
                                        )}
                                    >
                                        {isApproved ? (
                                            <CheckCircle2 className="h-4 w-4" />
                                        ) : isRejected ? (
                                            <XCircle className="h-4 w-4" />
                                        ) : (
                                            <AlertCircle className="h-4 w-4" />
                                        )}
                                    </span>

                                    <div className="min-w-0">
                                        <p className="text-sm font-bold text-foreground truncate">
                                            {log.user.name}{" "}
                                            <span className="font-normal text-xs text-muted-foreground">
                                                ({log.user.email})
                                            </span>
                                        </p>
                                        <div className="mt-1 flex flex-wrap items-center gap-1.5 text-xs text-muted-foreground">
                                            <span className="rounded bg-muted px-1.5 py-0.5 font-mono text-[10px] font-bold uppercase text-foreground">
                                                {log.action.replace(/_/g, " ")}
                                            </span>
                                            <span>·</span>
                                            <span className="font-semibold text-foreground">
                                                {targetLabel}
                                            </span>
                                        </div>
                                    </div>
                                </div>

                                <span className="font-mono text-xs text-muted-foreground shrink-0">
                                    {new Date(log.createdAt).toLocaleString()}
                                </span>
                            </article>
                        );
                    })}
                </div>
            )}

            {cursor && (
                <div className="pt-2 flex justify-center">
                    <Button
                        type="button"
                        variant="outline"
                        disabled={loadingMore}
                        onClick={() => void loadOlder()}
                        className="h-10 rounded-xl font-bold px-6"
                    >
                        {loadingMore && <Loader2 className="h-4 w-4 mr-2 animate-spin" />}
                        <span>{loadingMore ? "Loading older logs..." : "Load Older Logs"}</span>
                    </Button>
                </div>
            )}
        </div>
    );
}
