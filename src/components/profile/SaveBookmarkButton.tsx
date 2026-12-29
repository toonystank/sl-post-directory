"use client";

import * as React from "react";
import { useSession } from "next-auth/react";
import { Bookmark, BookmarkCheck, Loader2 } from "lucide-react";
import { useRouter } from "@/navigation";
import { showNativeToast } from "@/components/shell/NativeToast";
import { cn } from "@/lib/utils";

interface SaveBookmarkButtonProps {
    targetType: "OFFICE" | "PLACE";
    targetSlug: string;
    label: string;
    subtitle?: string | null;
    postalCode?: string | null;
    className?: string;
    compact?: boolean;
}

// Lightweight client-side bookmark set cache so multiple pages don't re-fetch needlessly
let cachedKeys: Set<string> | null = null;
let fetchPromise: Promise<Set<string>> | null = null;

async function loadBookmarkKeys(): Promise<Set<string>> {
    if (cachedKeys) return cachedKeys;
    if (!fetchPromise) {
        fetchPromise = fetch("/api/user/bookmarks", { cache: "no-store" })
            .then((res) => (res.ok ? res.json() : { bookmarks: [] }))
            .then((data: { bookmarks?: Array<{ targetType: string; targetSlug: string }> }) => {
                const next = new Set<string>();
                for (const b of data.bookmarks || []) {
                    next.add(`${b.targetType}:${b.targetSlug}`);
                }
                cachedKeys = next;
                return next;
            })
            .catch(() => new Set<string>())
            .finally(() => {
                fetchPromise = null;
            });
    }
    return fetchPromise;
}

export default function SaveBookmarkButton({
    targetType,
    targetSlug,
    label,
    subtitle,
    postalCode,
    className,
    compact = false,
}: SaveBookmarkButtonProps) {
    const { status } = useSession();
    const router = useRouter();
    const key = `${targetType}:${targetSlug}`;
    const [saved, setSaved] = React.useState(false);
    const [busy, setBusy] = React.useState(false);

    React.useEffect(() => {
        if (status !== "authenticated") {
            setSaved(false);
            cachedKeys = null;
            return;
        }
        let cancelled = false;
        void loadBookmarkKeys().then((keys) => {
            if (!cancelled) setSaved(keys.has(key));
        });
        return () => {
            cancelled = true;
        };
    }, [status, key]);

    const handleToggle = async () => {
        if (status !== "authenticated") {
            const currentPath =
                typeof window !== "undefined" ? window.location.pathname : "/";
            router.push(`/login?callbackUrl=${encodeURIComponent(currentPath)}`);
            return;
        }

        if (busy) return;
        setBusy(true);
        const nextSaved = !saved;
        setSaved(nextSaved);

        try {
            if (nextSaved) {
                const res = await fetch("/api/user/bookmarks", {
                    method: "POST",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({
                        targetType,
                        targetSlug,
                        label,
                        subtitle: subtitle || null,
                        postalCode: postalCode || null,
                    }),
                });
                if (!res.ok) throw new Error("Save failed");
                if (cachedKeys) cachedKeys.add(key);
                showNativeToast(`Saved ${label} to your account`);
            } else {
                const res = await fetch(
                    `/api/user/bookmarks?targetType=${encodeURIComponent(targetType)}&targetSlug=${encodeURIComponent(targetSlug)}`,
                    { method: "DELETE" }
                );
                if (!res.ok) throw new Error("Remove failed");
                if (cachedKeys) cachedKeys.delete(key);
                showNativeToast(`Removed ${label} from saved`);
            }
        } catch {
            setSaved(!nextSaved);
            showNativeToast("Could not update saved item. Try again.");
        } finally {
            setBusy(false);
        }
    };

    return (
        <button
            type="button"
            onClick={() => void handleToggle()}
            disabled={busy}
            aria-pressed={saved}
            title={saved ? "Remove from Saved" : "Save to your Lanka Post account"}
            className={cn(
                "tap inline-flex items-center justify-center gap-1.5 rounded-lg border font-semibold transition-colors",
                compact ? "h-9 px-3 text-xs" : "h-10 px-3.5 text-xs sm:text-sm",
                saved
                    ? "border-primary/40 bg-primary/10 text-primary hover:bg-primary/15"
                    : "border-border bg-card text-foreground hover:bg-muted/70",
                className
            )}
        >
            {busy ? (
                <Loader2 className="h-4 w-4 animate-spin shrink-0" aria-hidden="true" />
            ) : saved ? (
                <BookmarkCheck className="h-4 w-4 shrink-0" aria-hidden="true" />
            ) : (
                <Bookmark className="h-4 w-4 shrink-0" aria-hidden="true" />
            )}
            <span>{saved ? "Saved" : "Save"}</span>
        </button>
    );
}
