"use client";

import { useState, useMemo } from "react";
import { ShieldCheck, Check, X, Info, Loader2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Sheet, SheetContent } from "@/components/shell/Sheet";
import { showNativeToast } from "@/components/shell/NativeToast";
import { cn } from "@/lib/utils";

export interface ModerationEditItem {
    id: string;
    createdAt: Date | string;
    status: string;
    type: string;
    reason?: string | null;
    moderatorNote?: string | null;
    changes: string;
    postOfficeId?: string | null;
    requestedById: string;
    postOffice?: {
        name: string;
        postalCode: string;
        fields: Array<{ name: string; value: string }>;
    } | null;
    requestedBy: {
        name: string;
        email: string;
    };
}

interface ModerationQueueProps {
    initialPendingEdits: number;
    initialPendingEditItems: ModerationEditItem[];
    onCountChange?: (newOpenCount: number) => void;
}

type StatusFilter = "ALL" | "PENDING" | "MORE_INFO";

export default function ModerationQueue({
    initialPendingEdits,
    initialPendingEditItems,
    onCountChange,
}: ModerationQueueProps) {
    const [pendingEditItems, setPendingEditItems] =
        useState<ModerationEditItem[]>(initialPendingEditItems);
    const [statusFilter, setStatusFilter] = useState<StatusFilter>("ALL");
    const [pendingAction, setPendingAction] = useState<{
        item: ModerationEditItem;
        action: "APPROVE" | "REJECT" | "MORE_INFO";
    } | null>(null);
    const [moderatorNote, setModeratorNote] = useState("");
    const [processing, setProcessing] = useState(false);

    const openCount =
        pendingEditItems.length || (initialPendingEdits === 0 ? 0 : pendingEditItems.length);
    const pendingOnlyCount = useMemo(
        () => pendingEditItems.filter((item) => item.status === "PENDING").length,
        [pendingEditItems]
    );
    const moreInfoCount = useMemo(
        () => pendingEditItems.filter((item) => item.status === "MORE_INFO").length,
        [pendingEditItems]
    );

    const visibleItems = useMemo(() => {
        if (statusFilter === "ALL") return pendingEditItems;
        return pendingEditItems.filter((item) => item.status === statusFilter);
    }, [pendingEditItems, statusFilter]);

    const executeAction = async () => {
        if (!pendingAction) return;
        const { item, action } = pendingAction;
        setProcessing(true);

        try {
            const res = await fetch("/api/admin/moderate", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    requestId: item.id,
                    action,
                    moderatorNote: moderatorNote.trim() || undefined,
                }),
            });

            if (res.ok) {
                if (action === "MORE_INFO") {
                    setPendingEditItems((prev) =>
                        prev.map((row) =>
                            row.id === item.id
                                ? {
                                      ...row,
                                      status: "MORE_INFO",
                                      moderatorNote: moderatorNote.trim() || row.moderatorNote,
                                  }
                                : row
                        )
                    );
                    showNativeToast("Marked as More Info Sent");
                } else {
                    setPendingEditItems((prev) => {
                        const next = prev.filter((row) => row.id !== item.id);
                        onCountChange?.(next.length);
                        return next;
                    });
                    showNativeToast(
                        action === "APPROVE" ? "Edit approved & published" : "Edit request rejected"
                    );
                }
                setPendingAction(null);
                setModeratorNote("");
            } else {
                const err = (await res.json().catch(() => ({}))) as { error?: string };
                showNativeToast(err.error || "Failed to process request.");
            }
        } catch {
            showNativeToast("Network error occurred.");
        } finally {
            setProcessing(false);
        }
    };

    const renderVisualDiff = (edit: ModerationEditItem) => {
        const type = edit.type || "EDIT";
        const reason = edit.reason;
        const currentOffice: {
            name?: string;
            postalCode?: string;
            fields: Array<{ name: string; value: string }>;
        } = edit.postOffice || { fields: [] };

        if (type === "REMOVAL") {
            return (
                <div className="p-3.5 bg-destructive/10 text-destructive rounded-xl border border-destructive/25 text-xs sm:text-sm">
                    <span className="font-bold flex items-center gap-1.5 mb-1">
                        <ShieldCheck className="w-4 h-4" /> Removal Request Reason:
                    </span>
                    {reason || "No reason provided."}
                </div>
            );
        }

        try {
            const changes = JSON.parse(edit.changes || "{}") as {
                name?: string;
                postalCode?: string;
                fields?: Array<{ name: string; value: string }>;
            };

            const rows: Array<{
                field: string;
                before: string | null;
                after: string;
                kind: "add" | "change" | "same";
            }> = [];

            if (type === "ADD") {
                if (changes.name)
                    rows.push({ field: "Office Name", before: null, after: changes.name, kind: "add" });
                if (changes.postalCode)
                    rows.push({
                        field: "Postal Code",
                        before: null,
                        after: changes.postalCode,
                        kind: "add",
                    });
                for (const f of changes.fields || []) {
                    rows.push({ field: f.name, before: null, after: f.value, kind: "add" });
                }
            } else {
                const currentFieldMap = new Map(currentOffice.fields.map((f) => [f.name, f.value]));
                if (changes.name && changes.name !== currentOffice.name) {
                    rows.push({
                        field: "Office Name",
                        before: currentOffice.name || "",
                        after: changes.name,
                        kind: "change",
                    });
                }
                if (changes.postalCode && changes.postalCode !== currentOffice.postalCode) {
                    rows.push({
                        field: "Postal Code",
                        before: currentOffice.postalCode || "",
                        after: changes.postalCode,
                        kind: "change",
                    });
                }
                for (const f of changes.fields || []) {
                    const prevVal = currentFieldMap.get(f.name);
                    if (prevVal === undefined) {
                        rows.push({ field: f.name, before: null, after: f.value, kind: "add" });
                    } else if (prevVal !== f.value) {
                        rows.push({ field: f.name, before: prevVal, after: f.value, kind: "change" });
                    }
                }
            }

            return (
                <div className="space-y-2">
                    {reason && (
                        <p className="rounded-xl bg-muted/50 px-3 py-2 text-xs text-muted-foreground">
                            <strong className="text-foreground">Contributor Note:</strong> {reason}
                        </p>
                    )}
                    {rows.length === 0 ? (
                        <p className="text-xs italic text-muted-foreground">
                            No field differences detected against current record.
                        </p>
                    ) : (
                        <div className="rounded-xl border border-border overflow-hidden divide-y divide-border text-xs">
                            {rows.map((r, i) => (
                                <div
                                    key={`${r.field}-${i}`}
                                    className="grid grid-cols-1 sm:grid-cols-[140px_1fr_1fr] bg-background"
                                >
                                    <div className="px-3 py-2 font-mono font-bold text-muted-foreground bg-muted/30">
                                        {r.field}
                                    </div>
                                    <div className="px-3 py-2 bg-red-500/[0.06] text-red-700 dark:text-red-400">
                                        {r.before === null ? (
                                            <span className="italic opacity-60">— empty —</span>
                                        ) : (
                                            <span className="line-through">{r.before}</span>
                                        )}
                                    </div>
                                    <div className="px-3 py-2 bg-emerald-500/[0.08] text-emerald-800 dark:text-emerald-300 font-semibold">
                                        + {r.after}
                                    </div>
                                </div>
                            ))}
                        </div>
                    )}
                </div>
            );
        } catch {
            return <p className="text-xs italic text-muted-foreground">Could not parse changes.</p>;
        }
    };

    const actionLabels = {
        APPROVE: {
            title: "Approve & Publish Edit",
            confirm: "Approve & Publish",
            destructive: false,
            desc: "Apply these changes directly to the public directory and notify the contributor.",
        },
        MORE_INFO: {
            title: "Request More Information",
            confirm: "Send Request",
            destructive: false,
            desc: "Leave a short note explaining what verification or detail is needed from the contributor.",
        },
        REJECT: {
            title: "Reject Submission",
            confirm: "Reject Edit",
            destructive: true,
            desc: "Decline this submission without modifying the public directory entry.",
        },
    };

    return (
        <div className="space-y-4">
            {/* Filter Chips */}
            <div className="flex gap-2 overflow-x-auto scrollbar-hide pb-0.5">
                {(
                    [
                        { id: "ALL", label: `All Open (${openCount})` },
                        { id: "PENDING", label: `Pending (${pendingOnlyCount})` },
                        { id: "MORE_INFO", label: `More Info Sent (${moreInfoCount})` },
                    ] as Array<{ id: StatusFilter; label: string }>
                ).map((chip) => (
                    <button
                        key={chip.id}
                        type="button"
                        onClick={() => setStatusFilter(chip.id)}
                        className={cn(
                            "shrink-0 h-9 rounded-xl px-3.5 text-xs font-bold whitespace-nowrap transition-colors",
                            statusFilter === chip.id
                                ? "bg-primary text-primary-foreground"
                                : "border border-border bg-card text-muted-foreground hover:text-foreground"
                        )}
                    >
                        {chip.label}
                    </button>
                ))}
            </div>

            {visibleItems.length === 0 ? (
                <div className="rounded-2xl border border-dashed border-border bg-card p-12 text-center text-muted-foreground">
                    <ShieldCheck className="w-10 h-10 mx-auto mb-2 opacity-30" />
                    <p className="font-heading text-base font-extrabold text-foreground">All Clear</p>
                    <p className="text-xs mt-1">No edit requests match this filter.</p>
                </div>
            ) : (
                <div className="space-y-4">
                    {visibleItems.map((edit) => {
                        let fallbackName = "New Post Office";
                        let fallbackCode = "";
                        try {
                            const parsed = JSON.parse(edit.changes || "{}") as {
                                name?: string;
                                postalCode?: string;
                            };
                            if (parsed.name) fallbackName = parsed.name;
                            if (parsed.postalCode) fallbackCode = parsed.postalCode;
                        } catch {
                            // ignore
                        }
                        const officeName = edit.postOffice?.name || fallbackName;
                        const postalCode = edit.postOffice?.postalCode || fallbackCode;

                        return (
                            <article
                                key={edit.id}
                                className="rounded-2xl border border-border bg-card p-4 sm:p-5 space-y-4 shadow-xs"
                            >
                                <div className="flex flex-wrap items-start justify-between gap-3">
                                    <div className="min-w-0">
                                        <div className="flex flex-wrap items-center gap-1.5">
                                            <span
                                                className={cn(
                                                    "font-mono text-[10px] font-bold uppercase px-2 py-0.5 rounded",
                                                    edit.type === "ADD"
                                                        ? "bg-[#F5B700]/20 text-[#7A5400] dark:text-[#F5B700]"
                                                        : edit.type === "REMOVAL"
                                                          ? "bg-destructive/15 text-destructive"
                                                          : "bg-muted text-foreground"
                                                )}
                                            >
                                                {edit.type || "EDIT"}
                                            </span>
                                            {edit.status === "MORE_INFO" ? (
                                                <span className="font-mono text-[10px] font-bold uppercase px-2 py-0.5 rounded bg-amber-500/15 text-amber-800 dark:text-amber-300">
                                                    Needs Info
                                                </span>
                                            ) : (
                                                <span className="font-mono text-[10px] font-bold uppercase px-2 py-0.5 rounded bg-primary/10 text-primary">
                                                    Pending
                                                </span>
                                            )}
                                            {postalCode && (
                                                <span className="font-mono text-xs font-bold text-muted-foreground">
                                                    {postalCode}
                                                </span>
                                            )}
                                        </div>
                                        <h3 className="font-heading text-lg font-extrabold mt-1">
                                            {officeName}
                                        </h3>
                                        <p className="text-xs text-muted-foreground">
                                            Submitted by{" "}
                                            <strong className="text-foreground">
                                                {edit.requestedBy.name}
                                            </strong>{" "}
                                            ({edit.requestedBy.email}) ·{" "}
                                            {new Date(edit.createdAt).toLocaleDateString()}
                                        </p>
                                    </div>
                                </div>

                                {renderVisualDiff(edit)}

                                <div className="grid grid-cols-3 gap-2 pt-1">
                                    <button
                                        type="button"
                                        onClick={() => {
                                            setModeratorNote("");
                                            setPendingAction({ item: edit, action: "APPROVE" });
                                        }}
                                        className="h-10 inline-flex items-center justify-center gap-1.5 rounded-xl bg-emerald-600 px-3 text-xs font-bold text-white hover:bg-emerald-700 transition-colors"
                                    >
                                        <Check className="h-4 w-4" />
                                        <span>Approve</span>
                                    </button>
                                    <button
                                        type="button"
                                        onClick={() => {
                                            setModeratorNote(edit.moderatorNote || "");
                                            setPendingAction({ item: edit, action: "MORE_INFO" });
                                        }}
                                        className="h-10 inline-flex items-center justify-center gap-1.5 rounded-xl border border-amber-600/40 bg-amber-500/10 px-3 text-xs font-bold text-amber-800 dark:text-amber-300 hover:bg-amber-500/20 transition-colors"
                                    >
                                        <Info className="h-4 w-4" />
                                        <span>More Info</span>
                                    </button>
                                    <button
                                        type="button"
                                        onClick={() => {
                                            setModeratorNote("");
                                            setPendingAction({ item: edit, action: "REJECT" });
                                        }}
                                        className="h-10 inline-flex items-center justify-center gap-1.5 rounded-xl border border-destructive/30 bg-destructive/10 px-3 text-xs font-bold text-destructive hover:bg-destructive/20 transition-colors"
                                    >
                                        <X className="h-4 w-4" />
                                        <span>Reject</span>
                                    </button>
                                </div>
                            </article>
                        );
                    })}
                </div>
            )}

            {/* Action & Moderator Note Sheet */}
            <Sheet
                open={!!pendingAction}
                onOpenChange={(open) => {
                    if (!open) {
                        setPendingAction(null);
                        setModeratorNote("");
                    }
                }}
            >
                <SheetContent
                    title={pendingAction ? actionLabels[pendingAction.action].title : ""}
                    description={pendingAction ? actionLabels[pendingAction.action].desc : ""}
                    bodyClassName="space-y-4"
                    footer={
                        <div className="flex flex-col-reverse sm:flex-row sm:justify-end gap-2">
                            <Button
                                type="button"
                                variant="outline"
                                onClick={() => setPendingAction(null)}
                                className="h-10 rounded-xl"
                            >
                                Cancel
                            </Button>
                            <Button
                                type="button"
                                variant={
                                    pendingAction && actionLabels[pendingAction.action].destructive
                                        ? "destructive"
                                        : "default"
                                }
                                disabled={processing}
                                onClick={() => void executeAction()}
                                className="h-10 rounded-xl font-bold"
                            >
                                {processing && <Loader2 className="w-4 h-4 mr-1.5 animate-spin" />}
                                {pendingAction ? actionLabels[pendingAction.action].confirm : "Confirm"}
                            </Button>
                        </div>
                    }
                >
                    <div>
                        <label
                            htmlFor="mod-note"
                            className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1.5"
                        >
                            Moderator Note (Optional — shown to contributor)
                        </label>
                        <textarea
                            id="mod-note"
                            rows={3}
                            maxLength={500}
                            value={moderatorNote}
                            onChange={(e) => setModeratorNote(e.target.value)}
                            placeholder="e.g. Verified against official Sri Lanka Post directory, or please attach photo proof of new hours..."
                            className="w-full rounded-xl border border-input bg-background px-3 py-2.5 text-sm focus:outline-none focus:ring-2 focus:ring-primary/25"
                        />
                    </div>
                </SheetContent>
            </Sheet>
        </div>
    );
}
