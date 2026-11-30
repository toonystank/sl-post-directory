"use client";

import * as React from "react";
import { useTranslations } from "next-intl";
import { ArrowRight, X } from "lucide-react";
import { Link } from "@/navigation";
import { isBreakingAlertActive } from "@/lib/blog-shared";
import { triggerHaptic } from "@/lib/haptics";
import { cn } from "@/lib/utils";

export interface TickerNewsItem {
    slug: string;
    title: string;
    category: string;
    date: string;
    breakingUntil?: string | null;
    featured?: boolean;
}

interface NewsTickerBarProps {
    variant: "home-breaking" | "newsroom-wire";
    items: TickerNewsItem[];
    hasBreaking?: boolean;
}

const DISMISSED_BREAKING_KEY = "lpd_dismissed_breaking_v1";
const MOBILE_AUTO_COLLAPSE_MS = 10_000;

function formatRemainingShort(untilIso?: string | null): string | null {
    if (!untilIso) return null;
    const diffMs = new Date(untilIso).getTime() - Date.now();
    if (Number.isNaN(diffMs) || diffMs <= 0) return null;
    const hours = Math.ceil(diffMs / (1000 * 60 * 60));
    if (hours < 24) return `${hours}h`;
    const days = Math.ceil(hours / 24);
    return `${days}d`;
}

function formatRelativeTime(isoDate: string): string {
    const ms = Date.parse(isoDate);
    if (Number.isNaN(ms)) return "";
    const diffMins = Math.floor((Date.now() - ms) / 60_000);
    if (diffMins < 1) return "Just now";
    if (diffMins < 60) return `${diffMins}m ago`;
    const diffHours = Math.floor(diffMins / 60);
    if (diffHours < 24) return `${diffHours}h ago`;
    return new Date(ms).toLocaleDateString("en-US", { month: "short", day: "numeric" });
}

export default function NewsTickerBar({
    variant,
    items,
    hasBreaking = false,
}: NewsTickerBarProps) {
    const tHome = useTranslations("Home");
    const tBlog = useTranslations("Blog");

    const [mounted, setMounted] = React.useState(false);
    const [dismissed, setDismissed] = React.useState(false);
    const [expiredLocally, setExpiredLocally] = React.useState(false);
    const [paused, setPaused] = React.useState(false);
    const [progressPct, setProgressPct] = React.useState(100);
    const remainingMsRef = React.useRef(MOBILE_AUTO_COLLAPSE_MS);

    const mobileItems = React.useMemo(() => {
        if (variant !== "home-breaking" || !mounted) return [];
        const now = new Date();
        return items.filter((item) =>
            isBreakingAlertActive(
                {
                    published: true,
                    featured: item.featured ?? true,
                    category: item.category || "ALERT",
                    date: item.date,
                    breakingUntil: item.breakingUntil ?? null,
                },
                { now, mobile: true }
            )
        );
    }, [items, mounted, variant]);

    const mobileSignature = React.useMemo(
        () => mobileItems.map((i) => i.slug).join(","),
        [mobileItems]
    );

    React.useEffect(() => {
        setMounted(true);
    }, []);

    React.useEffect(() => {
        if (!mounted || variant !== "home-breaking" || !mobileSignature) return;
        try {
            const stored = window.sessionStorage.getItem(DISMISSED_BREAKING_KEY);
            if (stored === mobileSignature) {
                setDismissed(true);
            } else {
                setDismissed(false);
            }
        } catch {
            // ignore storage errors
        }
        remainingMsRef.current = MOBILE_AUTO_COLLAPSE_MS;
        setProgressPct(100);
        setExpiredLocally(false);
    }, [mounted, variant, mobileSignature]);

    React.useEffect(() => {
        if (
            !mounted ||
            variant !== "home-breaking" ||
            mobileItems.length === 0 ||
            dismissed ||
            expiredLocally
        ) {
            return;
        }

        let lastTick = Date.now();
        const intervalId = window.setInterval(() => {
            const now = Date.now();
            const delta = now - lastTick;
            lastTick = now;
            if (paused) return;

            remainingMsRef.current = Math.max(0, remainingMsRef.current - delta);
            setProgressPct((remainingMsRef.current / MOBILE_AUTO_COLLAPSE_MS) * 100);
            if (remainingMsRef.current <= 0) {
                window.clearInterval(intervalId);
                setExpiredLocally(true);
            }
        }, 100);

        return () => window.clearInterval(intervalId);
    }, [mounted, variant, mobileItems.length, dismissed, expiredLocally, paused]);

    if (items.length === 0) {
        return null;
    }

    const handleDismissMobile = () => {
        triggerHaptic("light");
        setDismissed(true);
        try {
            if (mobileSignature) {
                window.sessionStorage.setItem(DISMISSED_BREAKING_KEY, mobileSignature);
            }
        } catch {
            // ignore storage errors
        }
    };

    const categoryBadgeClass = (cat: string) => {
        const upper = (cat || "GUIDE").toUpperCase();
        if (upper === "ALERT") return "bg-red-600 text-white";
        if (upper === "TARIFF") return "bg-[#F5B700] text-[#1A1714]";
        if (upper === "NEWS") return "bg-white/15 text-white";
        return "bg-emerald-500/25 text-emerald-200";
    };

    const categoryShortLabel = (cat: string) => {
        const upper = (cat || "GUIDE").toUpperCase();
        if (upper === "ALERT") return tBlog("catAlert");
        if (upper === "TARIFF") return tBlog("catTariff");
        if (upper === "NEWS") return tBlog("catNews");
        return tBlog("catGuide");
    };

    if (variant === "home-breaking") {
        const showMobile = mounted && mobileItems.length > 0 && !dismissed && !expiredLocally;
        const primaryMobile = mobileItems[0];
        const mobileEndsLabel = primaryMobile
            ? formatRemainingShort(primaryMobile.breakingUntil)
            : null;

        return (
            <>
                {/* Desktop: Always visible while active breaking alerts exist */}
                <div className="hidden md:block border-b-2 border-foreground bg-[#1A1714] text-[#FBF7EF] dark:bg-[#0D0B09]">
                    <div className="container mx-auto px-4 h-10 flex items-center gap-3">
                        <div className="inline-flex items-center gap-2 shrink-0 pr-3 border-r border-white/20">
                            <span className="relative flex h-2.5 w-2.5" aria-hidden="true">
                                <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-red-400 opacity-75" />
                                <span className="relative inline-flex rounded-full h-2.5 w-2.5 bg-red-500" />
                            </span>
                            <span className="font-mono text-[11px] font-bold uppercase tracking-wider text-red-400">
                                {tHome("breakingBadge")}
                            </span>
                        </div>

                        <div className="news-ticker-viewport">
                            <div className="news-ticker-track gap-8 text-xs">
                                {[0, 1].map((dup) => (
                                    <React.Fragment key={dup}>
                                        {items.map((item) => (
                                            <React.Fragment key={`${dup}-${item.slug}`}>
                                                <Link
                                                    href={`/blog/${item.slug}`}
                                                    className="inline-flex items-center gap-2 hover:underline whitespace-nowrap"
                                                >
                                                    <span
                                                        className={cn(
                                                            "px-1.5 py-0.5 rounded font-mono text-[10px] font-bold uppercase",
                                                            categoryBadgeClass(item.category)
                                                        )}
                                                    >
                                                        {categoryShortLabel(item.category)}
                                                    </span>
                                                    <span className="font-semibold">{item.title}</span>
                                                    <span className="font-mono text-[10px] opacity-65">
                                                        {formatRelativeTime(item.date)}
                                                    </span>
                                                </Link>
                                                <span className="opacity-35" aria-hidden="true">
                                                    &bull;
                                                </span>
                                            </React.Fragment>
                                        ))}
                                    </React.Fragment>
                                ))}
                            </div>
                        </div>

                        <Link
                            href="/blog"
                            className="shrink-0 font-mono text-[11px] font-bold px-2.5 py-1 rounded border border-white/25 hover:bg-white/10 transition-colors inline-flex items-center gap-1"
                        >
                            <span>{tHome("newsroomCta")}</span>
                            <ArrowRight className="h-3 w-3" aria-hidden="true" />
                        </Link>
                    </div>
                </div>

                {/* Mobile: Conditional + time-limited & dismissible */}
                {showMobile && (
                    <div
                        className="md:hidden relative h-[36px] px-2.5 flex items-center gap-1.5 bg-[#1A1714] text-[#FBF7EF] dark:bg-[#0D0B09] border-b border-white/15 overflow-hidden"
                        onPointerEnter={() => setPaused(true)}
                        onPointerLeave={() => setPaused(false)}
                        onTouchStart={() => setPaused(true)}
                        onTouchEnd={() => setPaused(false)}
                    >
                        <Link
                            href={`/blog/${primaryMobile.slug}`}
                            onClick={() => triggerHaptic("light")}
                            className="inline-flex items-center gap-1 px-1.5 py-0.5 rounded bg-red-600 text-white font-mono text-[9px] font-extrabold uppercase shrink-0"
                        >
                            <span className="h-1.5 w-1.5 rounded-full bg-white animate-pulse" aria-hidden="true" />
                            <span>{tHome("breakingBadge")}</span>
                        </Link>

                        <div className="news-ticker-viewport">
                            <div className="news-ticker-track-fast gap-6 text-[11px] font-medium">
                                {[0, 1].map((dup) => (
                                    <React.Fragment key={dup}>
                                        {mobileItems.map((item) => (
                                            <React.Fragment key={`${dup}-${item.slug}`}>
                                                <Link
                                                    href={`/blog/${item.slug}`}
                                                    onClick={() => triggerHaptic("light")}
                                                    className="whitespace-nowrap hover:underline"
                                                >
                                                    {item.title}
                                                    <span className="opacity-65 font-mono text-[10px] ml-1.5">
                                                        &middot; {formatRelativeTime(item.date)}
                                                    </span>
                                                </Link>
                                                <span className="opacity-40" aria-hidden="true">
                                                    &bull;
                                                </span>
                                            </React.Fragment>
                                        ))}
                                    </React.Fragment>
                                ))}
                            </div>
                        </div>

                        {mobileEndsLabel && (
                            <span className="font-mono text-[9px] px-1.5 py-0.5 rounded bg-white/10 text-amber-300 shrink-0">
                                {mobileEndsLabel}
                            </span>
                        )}

                        <button
                            type="button"
                            onClick={handleDismissMobile}
                            aria-label="Dismiss breaking alert"
                            className="h-6 w-6 rounded-full inline-flex items-center justify-center text-white/80 hover:bg-white/15 shrink-0"
                        >
                            <X className="h-3.5 w-3.5" aria-hidden="true" />
                        </button>

                        <div
                            aria-hidden="true"
                            className="absolute bottom-0 left-0 h-[2px] bg-red-500 transition-[width] duration-100 ease-linear"
                            style={{ width: `${progressPct.toFixed(1)}%` }}
                        />
                    </div>
                )}
            </>
        );
    }

    // variant === "newsroom-wire" (shown on both mobile and desktop /blog)
    return (
        <div className="border-b-2 border-foreground bg-[#1A1714] text-[#FBF7EF] dark:bg-[#0D0B09]">
            <div className="container mx-auto px-3.5 md:px-4 h-9 flex items-center gap-2.5 md:gap-3">
                <div
                    className={cn(
                        "inline-flex items-center gap-1.5 shrink-0 pr-2.5 md:pr-3 border-r border-white/20",
                        hasBreaking ? "text-red-400" : "text-amber-400"
                    )}
                >
                    {hasBreaking && (
                        <span className="relative flex h-2 w-2" aria-hidden="true">
                            <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-red-400 opacity-75" />
                            <span className="relative inline-flex rounded-full h-2 w-2 bg-red-500" />
                        </span>
                    )}
                    <span className="font-mono text-[10px] font-extrabold uppercase tracking-wider">
                        <span className="md:hidden">
                            {hasBreaking ? tBlog("wireLiveMobile") : tBlog("wireUpdatesMobile")}
                        </span>
                        <span className="hidden md:inline">
                            {hasBreaking ? tBlog("wireBreakingDesktop") : tBlog("wireUpdatesDesktop")}
                        </span>
                    </span>
                </div>

                <div className="news-ticker-viewport">
                    <div className="news-ticker-track gap-7 text-[11px] md:text-xs">
                        {[0, 1].map((dup) => (
                            <React.Fragment key={dup}>
                                {items.map((item) => (
                                    <React.Fragment key={`${dup}-${item.slug}`}>
                                        <Link
                                            href={`/blog/${item.slug}`}
                                            className="inline-flex items-center gap-1.5 hover:underline whitespace-nowrap"
                                        >
                                            <span
                                                className={cn(
                                                    "px-1.5 py-0.5 rounded font-mono text-[9px] md:text-[10px] font-bold uppercase",
                                                    categoryBadgeClass(item.category)
                                                )}
                                            >
                                                {categoryShortLabel(item.category)}
                                            </span>
                                            <span className="font-medium md:font-semibold">{item.title}</span>
                                            <span className="font-mono text-[10px] opacity-60">
                                                {formatRelativeTime(item.date)}
                                            </span>
                                        </Link>
                                        <span className="opacity-35" aria-hidden="true">
                                            &bull;
                                        </span>
                                    </React.Fragment>
                                ))}
                            </React.Fragment>
                        ))}
                    </div>
                </div>
            </div>
        </div>
    );
}
