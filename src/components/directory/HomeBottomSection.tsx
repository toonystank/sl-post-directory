"use client";

import * as React from "react";
import Image from "next/image";
import { useTranslations } from "next-intl";
import { AlertTriangle, ChevronDown, ChevronRight, Truck, ArrowRight } from "lucide-react";
import { Link } from "@/navigation";
import { Button } from "@/components/ui/button";
import CountryFlag from "@/components/brand/CountryFlag";
import Postmark from "@/components/brand/Postmark";
import { triggerHaptic } from "@/lib/haptics";
import { cn } from "@/lib/utils";

const POPULAR_RATE_LINKS = [
    { href: "/rates/taiwan", label: "Taiwan", flagCode: "TW", sub: "EMS · Air Mail" },
    { href: "/rates/united-kingdom", label: "United Kingdom", flagCode: "GB", sub: "EMS · Air Mail" },
    { href: "/rates/united-states", label: "United States", flagCode: "US", sub: "EMS · Air Mail" },
    { href: "/rates/australia", label: "Australia", flagCode: "AU", sub: "EMS · Air Mail" },
    { href: "/rates/united-arab-emirates", label: "UAE / Dubai", flagCode: "AE", sub: "EMS · Air Mail" },
    { href: "/rates/japan", label: "Japan", flagCode: "JP", sub: "EMS · Air Mail" },
    { href: "/rates/canada", label: "Canada", flagCode: "CA", sub: "EMS · Air Mail" },
    { href: "/rates/india", label: "India", flagCode: "IN", sub: "EMS · Air Mail" },
    { href: "/rates/local", label: "Local & SLP Courier", flagCode: "LK", sub: "Islandwide" },
    { href: "/rates/cod", label: "COD Charges", flagCode: "LK", sub: "Cash on Delivery" },
];

const TRACKING_HISTORY_KEY = "lpd_tracking_history_v1";
const TERMINAL_STATUSES = new Set([
    "delivered",
    "settled",
    "returned",
    "not_found",
    "error",
]);

interface ActiveParcelPeek {
    barcode: string;
    service: string;
    statusLabel: string;
    statusCategory: string;
    checkedLabel: string;
}

function formatRelativeCheckTime(iso?: string): string {
    if (!iso) return "";
    const ts = new Date(iso).getTime();
    if (!Number.isFinite(ts)) return "";
    const diffMins = Math.max(0, Math.floor((Date.now() - ts) / 60_000));
    if (diffMins < 1) return "Just now";
    if (diffMins < 60) return `${diffMins}m ago`;
    const diffHours = Math.floor(diffMins / 60);
    if (diffHours < 24) return `${diffHours}h ago`;
    const diffDays = Math.floor(diffHours / 24);
    return `${diffDays}d ago`;
}

export interface DivisionLink {
    name: string;
    slug: string;
    count?: number;
    prefix?: string;
}

export interface HomeNewsItem {
    slug: string;
    title: string;
    excerpt: string;
    date: string;
    readingTime: number;
    tags: string[];
    category: string;
    coverImage: string | null;
    featured: boolean;
    sourceDomain?: string | null;
    availableLocales?: string[];
    breakingUntil?: string | null;
}

const CATEGORY_BADGE: Record<string, string> = {
    ALERT: "border-foreground bg-primary text-primary-foreground",
    TARIFF: "border-foreground bg-secondary text-secondary-foreground",
    NEWS: "border-foreground/60 bg-background text-foreground",
    GUIDE: "border-border bg-muted text-foreground",
};

const LOCALE_CHIP: Record<string, string> = {
    en: "EN",
    si: "සිං",
    ta: "த",
};

function formatShortDate(iso: string): string {
    const ms = Date.parse(iso);
    if (Number.isNaN(ms)) return "";
    return new Date(ms).toLocaleDateString("en-US", {
        month: "short",
        day: "numeric",
    });
}

export default function HomeBottomSection({
    children,
    divisions = [],
    breakingAlerts = [],
    latestPosts = [],
}: {
    children: React.ReactNode;
    divisions?: DivisionLink[];
    breakingAlerts?: HomeNewsItem[];
    latestPosts?: HomeNewsItem[];
}) {
    const t = useTranslations("Home");
    const tBlog = useTranslations("Blog");
    const [divisionsOpen, setDivisionsOpen] = React.useState(false);
    const [desktopDivisionsExpanded, setDesktopDivisionsExpanded] = React.useState(false);
    const [activeParcel, setActiveParcel] = React.useState<ActiveParcelPeek | null>(null);

    React.useEffect(() => {
        if (typeof window === "undefined") return;
        const readLatestParcel = () => {
            try {
                const raw = window.localStorage.getItem(TRACKING_HISTORY_KEY);
                if (!raw) {
                    setActiveParcel(null);
                    return;
                }
                const parsed = JSON.parse(raw) as Array<{
                    barcode?: string;
                    service?: string;
                    statusLabel?: string;
                    statusCategory?: string;
                    checkedAt?: string;
                }>;
                if (!Array.isArray(parsed) || parsed.length === 0) {
                    setActiveParcel(null);
                    return;
                }
                const valid = parsed.filter((e) => e?.barcode && e?.statusLabel);
                if (valid.length === 0) {
                    setActiveParcel(null);
                    return;
                }
                const chosen =
                    valid.find(
                        (e) =>
                            e.statusCategory && !TERMINAL_STATUSES.has(e.statusCategory)
                    ) ?? valid[0];
                const relTime = formatRelativeCheckTime(chosen.checkedAt);
                const svcLabel = chosen.service === "slp" ? "SLP Courier" : "COD Parcel";
                setActiveParcel({
                    barcode: String(chosen.barcode),
                    service: svcLabel,
                    statusLabel: String(chosen.statusLabel),
                    statusCategory: String(chosen.statusCategory || "in_transit"),
                    checkedLabel: relTime
                        ? `${svcLabel} · Checked ${relTime}`
                        : `${svcLabel} · Tap to refresh`,
                });
            } catch {
                setActiveParcel(null);
            }
        };

        readLatestParcel();
        window.addEventListener("storage", readLatestParcel);
        window.addEventListener("focus", readLatestParcel);
        return () => {
            window.removeEventListener("storage", readLatestParcel);
            window.removeEventListener("focus", readLatestParcel);
        };
    }, []);

    const categoryLabel = (cat: string) => {
        const upper = (cat || "GUIDE").toUpperCase();
        if (upper === "ALERT") return tBlog("catAlert");
        if (upper === "TARIFF") return tBlog("catTariff");
        if (upper === "NEWS") return tBlog("catNews");
        return tBlog("catGuide");
    };

    const hasBreaking = breakingAlerts.length > 0;
    const spotlightPost = breakingAlerts[0] ?? latestPosts[0] ?? null;
    const wirePosts = latestPosts
        .filter((p) => p.slug !== spotlightPost?.slug)
        .slice(0, 4);
    const guidePosts = React.useMemo(() => {
        const guides = latestPosts.filter((p) => p.category === "GUIDE");
        return (guides.length >= 3 ? guides : latestPosts).slice(0, 3);
    }, [latestPosts]);

    const visibleDesktopDivisions = desktopDivisionsExpanded
        ? divisions
        : divisions.slice(0, 12);

    return (
        <section className="bg-card/50 py-6 md:py-10 flex-1">
            {/* ==================== MOBILE BOTTOM (PRESERVED) ==================== */}
            <div className="md:hidden container mx-auto px-4 space-y-6">
                {activeParcel && (
                    <Link
                        href={`/track?q=${encodeURIComponent(activeParcel.barcode)}`}
                        onClick={() => triggerHaptic("light")}
                        className="tap flex items-center gap-3 rounded-2xl border border-border bg-card p-3.5 shadow-[var(--shadow-elev-1)] hover:border-foreground/40 transition-colors"
                    >
                        <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-secondary/25 text-foreground">
                            <Truck className="h-5 w-5" aria-hidden="true" />
                        </span>
                        <span className="min-w-0 flex-1">
                            <span className="flex items-center gap-2">
                                <span className="font-mono text-xs font-extrabold tracking-wide text-foreground truncate">
                                    {activeParcel.barcode}
                                </span>
                                <span className="rounded-full bg-secondary px-2 py-0.5 text-[10px] font-extrabold uppercase tracking-tight text-secondary-foreground shrink-0">
                                    {activeParcel.statusLabel}
                                </span>
                            </span>
                            <span className="block text-xs text-muted-foreground truncate mt-0.5">
                                {activeParcel.checkedLabel} · {t("tapToRefresh")}
                            </span>
                        </span>
                        <ChevronRight className="h-4 w-4 shrink-0 text-muted-foreground" aria-hidden="true" />
                    </Link>
                )}

                {/* Popular Postage Rate Links */}
                <div className="rounded-2xl border border-border bg-card p-4 sm:p-5 shadow-[var(--shadow-elev-1)]">
                    <div className="flex items-center justify-between gap-2 mb-3">
                        <h2 className="font-heading text-lg sm:text-xl font-extrabold [font-stretch:82%]">
                            Popular Sri Lanka Post Rates
                        </h2>
                        <Link
                            href="/rates"
                            className="text-xs sm:text-sm font-semibold text-primary hover:underline shrink-0"
                        >
                            All countries &rarr;
                        </Link>
                    </div>
                    <div className="flex gap-2 overflow-x-auto scrollbar-hide snap-carousel pb-1">
                        {POPULAR_RATE_LINKS.map((item) => (
                            <Link
                                key={item.href}
                                href={item.href}
                                onClick={() => triggerHaptic("light")}
                                className="tap inline-flex shrink-0 items-center gap-1.5 rounded-full border border-border bg-background px-3 py-1.5 font-mono text-xs font-semibold hover:border-foreground hover:bg-secondary/35 transition-colors whitespace-nowrap"
                            >
                                <CountryFlag
                                    code={item.flagCode}
                                    decorative
                                    className="w-4 h-3 shrink-0"
                                />
                                <span>{item.label}</span>
                            </Link>
                        ))}
                    </div>
                </div>

                {/* Browse Post Offices by Postal Division */}
                {divisions.length > 0 && (
                    <div className="rounded-2xl border border-border bg-card p-4 sm:p-5 shadow-[var(--shadow-elev-1)]">
                        <div className="flex items-center justify-between gap-2">
                            <h2 className="font-heading text-lg sm:text-xl font-extrabold [font-stretch:82%]">
                                Browse Post Offices by Division
                            </h2>
                            <button
                                type="button"
                                onClick={() => {
                                    triggerHaptic("selection");
                                    setDivisionsOpen((prev) => !prev);
                                }}
                                aria-expanded={divisionsOpen}
                                className="tap inline-flex items-center gap-1 rounded-full border border-border bg-background px-2.5 py-1 font-mono text-[11px] font-bold text-foreground shrink-0"
                            >
                                <span>{divisions.length}</span>
                                <ChevronDown
                                    className={cn(
                                        "h-3.5 w-3.5 transition-transform duration-150",
                                        divisionsOpen && "rotate-180"
                                    )}
                                    aria-hidden="true"
                                />
                            </button>
                        </div>
                        <div
                            className={cn(
                                "gap-2 mt-3",
                                divisionsOpen
                                    ? "flex flex-wrap"
                                    : "flex overflow-x-auto scrollbar-hide snap-carousel pb-1"
                            )}
                        >
                            {divisions.map((div) => (
                                <Link
                                    key={div.slug}
                                    href={`/district/${div.slug}`}
                                    className="tap shrink-0 whitespace-nowrap rounded-full border border-border bg-background px-3 py-1.5 text-xs font-semibold hover:border-foreground hover:bg-secondary/35 transition-colors"
                                >
                                    {div.name}
                                </Link>
                            ))}
                        </div>
                    </div>
                )}

                <div>
                    <div className="flex items-center justify-between mb-4">
                        <h2 className="font-heading text-2xl font-extrabold [font-stretch:82%]">
                            {t("latestGuides")}
                        </h2>
                        <Link href="/blog" className="text-sm font-semibold text-primary hover:underline">
                            {t("viewAll")} &rarr;
                        </Link>
                    </div>
                    {children}
                </div>

                <div className="rounded-2xl border border-border bg-card p-6 shadow-[var(--shadow-elev-1)] flex flex-col justify-between gap-4 overflow-hidden">
                    <div className="airmail-stripe -mx-6 -mt-6 mb-2 h-1.5" aria-hidden="true" />
                    <div className="flex items-start justify-between gap-3">
                        <h3 className="font-heading text-2xl font-extrabold [font-stretch:82%]">
                            {t("ratesTitle")}
                        </h3>
                        <Postmark code="LKR" size="sm" tone="red" rotate={-10} />
                    </div>
                    <p className="text-sm text-muted-foreground leading-relaxed">
                        {t("ratesBody")}
                    </p>
                    <Button asChild className="w-full rounded-xl">
                        <Link href="/calculator">{t("ratesCta")}</Link>
                    </Button>
                </div>

                <p className="mt-8 text-center text-xs text-muted-foreground">
                    {t("note")}
                </p>
            </div>

            {/* ==================== DESKTOP PORTAL & GAZETTE ==================== */}
            <div className="hidden md:block container mx-auto px-4 lg:px-6 space-y-10">
                {/* 1. Postal Gazette Band */}
                {spotlightPost && (
                    <div className="rounded-xl border-2 border-foreground bg-muted/60 p-5 lg:p-6">
                        <div className="flex items-center justify-between gap-4 mb-4">
                            <div className="flex items-center gap-2.5">
                                <span
                                    className={cn(
                                        "rounded-sm px-2 py-0.5 font-mono text-[10px] font-extrabold uppercase tracking-wider",
                                        hasBreaking
                                            ? "bg-primary text-primary-foreground"
                                            : "bg-secondary text-secondary-foreground"
                                    )}
                                >
                                    {hasBreaking ? t("breakingAlert") : t("gazetteBadge")}
                                </span>
                                <h2 className="font-heading text-2xl font-extrabold [font-stretch:82%]">
                                    {hasBreaking ? t("gazetteBreakingHeading") : t("latestGuides")}
                                </h2>
                            </div>
                            <Link
                                href="/blog"
                                className="text-xs lg:text-sm font-bold text-primary hover:underline inline-flex items-center gap-1 shrink-0"
                            >
                                <span>{t("openNewsroom")}</span>
                                <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                            </Link>
                        </div>

                        <div className="grid grid-cols-12 gap-6 items-stretch">
                            {/* Left 7 Cols: Spotlight Story */}
                            <Link
                                href={`/blog/${spotlightPost.slug}`}
                                className="col-span-7 group rounded-xl border-2 border-foreground bg-card shadow-[4px_4px_0_0_hsl(var(--foreground))] overflow-hidden grid grid-cols-12 hover:-translate-y-0.5 transition-transform"
                            >
                                <div className="col-span-5 relative border-r border-border bg-muted overflow-hidden min-h-[200px]">
                                    {spotlightPost.coverImage ? (
                                        <Image
                                            src={`${spotlightPost.coverImage.endsWith("/") ? spotlightPost.coverImage : `${spotlightPost.coverImage}/`}-/preview/800x500/-/quality/smart/`}
                                            alt={spotlightPost.title}
                                            fill
                                            unoptimized
                                            className="object-cover transition-transform duration-300 group-hover:scale-[1.03]"
                                        />
                                    ) : (
                                        <div
                                            className={cn(
                                                "h-full w-full flex flex-col items-center justify-center p-5 text-center",
                                                hasBreaking
                                                    ? "bg-[#1D4E9E] text-white"
                                                    : "bg-muted text-foreground"
                                            )}
                                        >
                                            {hasBreaking ? (
                                                <AlertTriangle className="h-10 w-10 text-[#F5B700] mb-2" aria-hidden="true" />
                                            ) : (
                                                <Postmark code="POST" size="md" tone="red" rotate={-8} />
                                            )}
                                            <span className="mt-2 font-mono text-[10px] font-bold uppercase tracking-widest opacity-80">
                                                {categoryLabel(spotlightPost.category)}
                                            </span>
                                        </div>
                                    )}
                                </div>

                                <div className="col-span-7 p-5 flex flex-col justify-between gap-3">
                                    <div>
                                        <div className="flex flex-wrap items-center gap-2 mb-2">
                                            <span
                                                className={cn(
                                                    "rounded-sm border px-2 py-0.5 font-mono text-[10px] font-bold uppercase tracking-wider",
                                                    CATEGORY_BADGE[spotlightPost.category] ||
                                                        CATEGORY_BADGE.GUIDE
                                                )}
                                            >
                                                {categoryLabel(spotlightPost.category)}
                                            </span>
                                            <span className="font-mono text-[11px] text-muted-foreground">
                                                {formatShortDate(spotlightPost.date)} &middot;{" "}
                                                {tBlog("minRead", {
                                                    minutes: spotlightPost.readingTime,
                                                })}
                                            </span>
                                            {spotlightPost.availableLocales && spotlightPost.availableLocales.length > 1 && (
                                                <span className="inline-flex items-center gap-1 ml-auto">
                                                    {spotlightPost.availableLocales.map((loc) => (
                                                        <span
                                                            key={loc}
                                                            className="rounded border border-border bg-background px-1.5 py-0.5 font-mono text-[9px] font-bold text-foreground"
                                                        >
                                                            {LOCALE_CHIP[loc] || loc.toUpperCase()}
                                                        </span>
                                                    ))}
                                                </span>
                                            )}
                                        </div>
                                        <h3 className="display text-2xl font-extrabold leading-tight group-hover:text-primary transition-colors line-clamp-2">
                                            {spotlightPost.title}
                                        </h3>
                                        <p className="mt-2 text-xs lg:text-sm text-muted-foreground leading-relaxed line-clamp-3">
                                            {spotlightPost.excerpt}
                                        </p>
                                    </div>
                                    <div className="flex items-center justify-between pt-2.5 border-t border-border text-xs font-bold">
                                        <span className="font-mono text-muted-foreground truncate">
                                            {spotlightPost.sourceDomain
                                                ? spotlightPost.sourceDomain
                                                : tBlog("minRead", { minutes: spotlightPost.readingTime })}
                                        </span>
                                        <span className="text-primary inline-flex items-center gap-1 shrink-0">
                                            <span>{tBlog("readMore")}</span>
                                            <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                                        </span>
                                    </div>
                                </div>
                            </Link>

                            {/* Right 5 Cols: Latest Wire Updates */}
                            <div className="col-span-5 rounded-xl border-2 border-foreground bg-card shadow-[3px_3px_0_0_hsl(var(--foreground))] p-4 flex flex-col justify-between">
                                <div className="flex items-center justify-between pb-2.5 border-b border-border">
                                    <span className="font-mono text-[11px] font-bold uppercase tracking-wider text-foreground">
                                        {t("latestWireTitle")}
                                    </span>
                                    {hasBreaking && (
                                        <span className="inline-flex items-center gap-1 font-mono text-[10px] font-bold text-primary">
                                            <span className="h-1.5 w-1.5 rounded-full bg-primary animate-pulse" aria-hidden="true" />
                                            LIVE
                                        </span>
                                    )}
                                </div>

                                <div className="divide-y divide-border flex-1 flex flex-col justify-center">
                                    {wirePosts.map((item) => (
                                        <Link
                                            key={item.slug}
                                            href={`/blog/${item.slug}`}
                                            className="py-2.5 flex items-start gap-2.5 hover:opacity-80 transition-opacity"
                                        >
                                            <span
                                                className={cn(
                                                    "mt-0.5 shrink-0 rounded-sm border px-1.5 py-0.5 font-mono text-[9px] font-bold uppercase",
                                                    CATEGORY_BADGE[item.category] ||
                                                        CATEGORY_BADGE.GUIDE
                                                )}
                                            >
                                                {categoryLabel(item.category)}
                                            </span>
                                            <span className="min-w-0 flex-1">
                                                <span className="block text-xs font-bold text-foreground leading-snug line-clamp-1">
                                                    {item.title}
                                                </span>
                                                <span className="block font-mono text-[10px] text-muted-foreground mt-0.5">
                                                    {formatShortDate(item.date)} &middot;{" "}
                                                    {tBlog("minRead", { minutes: item.readingTime })}
                                                </span>
                                            </span>
                                        </Link>
                                    ))}
                                </div>
                            </div>
                        </div>
                    </div>
                )}

                {/* 2. Asymmetric 12-Col Bento (8 Cols Rates + Divisions / 4 Cols Companion Rail) */}
                <div className="grid grid-cols-12 gap-8 items-start">
                    {/* Left 8 Cols */}
                    <div className="col-span-8 space-y-6">
                        {/* Popular Sri Lanka Post Rates: 5-column structured card grid */}
                        <div className="rounded-xl border-2 border-foreground bg-card p-5">
                            <div className="flex items-center justify-between gap-4 mb-4">
                                <div>
                                    <h2 className="font-heading text-xl font-extrabold [font-stretch:82%]">
                                        Popular Sri Lanka Post Rates
                                    </h2>
                                    <p className="text-xs text-muted-foreground mt-0.5">
                                        {t("popularRatesSub")}
                                    </p>
                                </div>
                                <Link
                                    href="/rates"
                                    className="text-xs font-bold text-primary hover:underline shrink-0"
                                >
                                    All countries &rarr;
                                </Link>
                            </div>
                            <div className="grid grid-cols-2 lg:grid-cols-5 gap-2.5">
                                {POPULAR_RATE_LINKS.map((item) => (
                                    <Link
                                        key={item.href}
                                        href={item.href}
                                        className="tap rounded-lg border border-border bg-background p-2.5 hover:border-foreground transition-colors"
                                    >
                                        <div className="flex items-center gap-1.5 text-xs font-bold text-foreground">
                                            <CountryFlag
                                                code={item.flagCode}
                                                decorative
                                                className="w-4 h-3 shrink-0"
                                            />
                                            <span className="truncate">{item.label}</span>
                                        </div>
                                        <div className="font-mono text-[10px] text-muted-foreground mt-1 truncate">
                                            {item.sub}
                                        </div>
                                    </Link>
                                ))}
                            </div>
                        </div>

                        {/* Browse Post Offices by Postal Division: 4-col structured index grid */}
                        {divisions.length > 0 && (
                            <div className="rounded-xl border-2 border-foreground bg-card p-5">
                                <div className="flex items-center justify-between gap-4 mb-4">
                                    <div>
                                        <h2 className="font-heading text-xl font-extrabold [font-stretch:82%]">
                                            Browse Post Offices by Division
                                        </h2>
                                        <p className="text-xs text-muted-foreground mt-0.5">
                                            {t("divisionsSub", { count: divisions.length })}
                                        </p>
                                    </div>
                                    <div className="flex items-center gap-3 shrink-0">
                                        {divisions.length > 12 && (
                                            <button
                                                type="button"
                                                onClick={() =>
                                                    setDesktopDivisionsExpanded((prev) => !prev)
                                                }
                                                className="font-mono text-xs font-bold text-muted-foreground hover:text-foreground cursor-pointer"
                                            >
                                                {desktopDivisionsExpanded
                                                    ? t("showLess")
                                                    : t("showAllCount", { count: divisions.length })}
                                            </button>
                                        )}
                                        <Link
                                            href="/browse"
                                            className="text-xs font-bold text-primary hover:underline"
                                        >
                                            All offices &rarr;
                                        </Link>
                                    </div>
                                </div>

                                <div className="grid grid-cols-2 lg:grid-cols-4 gap-2.5 text-xs">
                                    {visibleDesktopDivisions.map((div) => (
                                        <Link
                                            key={div.slug}
                                            href={`/district/${div.slug}`}
                                            className="tap flex items-center justify-between gap-2 rounded-lg border border-border bg-background px-3 py-2 hover:border-foreground transition-colors"
                                        >
                                            <span className="min-w-0 truncate">
                                                {div.prefix && (
                                                    <strong className="font-mono text-primary mr-1.5">
                                                        {div.prefix}
                                                    </strong>
                                                )}
                                                <span className="font-semibold text-foreground">
                                                    {div.name}
                                                </span>
                                            </span>
                                            {typeof div.count === "number" && (
                                                <span className="font-mono text-[11px] text-muted-foreground shrink-0">
                                                    {div.count}
                                                </span>
                                            )}
                                        </Link>
                                    ))}
                                </div>
                            </div>
                        )}
                    </div>

                    {/* Right 4 Cols: Companion Rail */}
                    <div className="col-span-4 space-y-5">
                        {activeParcel ? (
                            <Link
                                href={`/track?q=${encodeURIComponent(activeParcel.barcode)}`}
                                className="tap block rounded-xl border-2 border-foreground bg-card p-4 shadow-[3px_3px_0_0_hsl(var(--foreground))] hover:-translate-y-0.5 transition-transform"
                            >
                                <div className="flex items-center justify-between gap-2 mb-2">
                                    <span className="font-mono text-[10px] font-bold uppercase tracking-wider text-muted-foreground">
                                        {t("recentTrackedLabel")}
                                    </span>
                                    <span className="rounded-full bg-secondary px-2 py-0.5 text-[10px] font-extrabold uppercase text-secondary-foreground">
                                        {activeParcel.statusLabel}
                                    </span>
                                </div>
                                <div className="font-mono text-sm font-extrabold text-foreground truncate">
                                    {activeParcel.barcode}
                                </div>
                                <div className="text-[11px] text-muted-foreground truncate mt-0.5">
                                    {activeParcel.checkedLabel}
                                </div>
                                <div className="mt-3 pt-2.5 border-t border-border flex items-center justify-between text-xs font-bold">
                                    <span className="text-muted-foreground inline-flex items-center gap-1.5">
                                        <Truck className="h-3.5 w-3.5" aria-hidden="true" />
                                        <span>{t("tapToRefresh")}</span>
                                    </span>
                                    <span className="text-primary">{t("viewTimeline")} &rarr;</span>
                                </div>
                            </Link>
                        ) : (
                            <div className="rounded-xl border-2 border-foreground bg-card p-5 shadow-[3px_3px_0_0_hsl(var(--foreground))] flex flex-col justify-between gap-3 overflow-hidden">
                                <div className="airmail-stripe -mx-5 -mt-5 mb-1 h-1.5" aria-hidden="true" />
                                <div className="flex items-start justify-between gap-3">
                                    <h3 className="font-heading text-xl font-extrabold [font-stretch:82%]">
                                        {t("ratesTitle")}
                                    </h3>
                                    <Postmark code="LKR" size="sm" tone="red" rotate={-10} />
                                </div>
                                <p className="text-xs text-muted-foreground leading-relaxed">
                                    {t("ratesBody")}
                                </p>
                                <Button asChild className="w-full rounded-md" size="sm">
                                    <Link href="/calculator">{t("ratesCta")}</Link>
                                </Button>
                            </div>
                        )}

                        {/* Essential Postal Guides Numbered List */}
                        {guidePosts.length > 0 && (
                            <div className="rounded-xl border-2 border-foreground bg-card p-4">
                                <div className="flex items-center justify-between mb-3 pb-2 border-b border-border">
                                    <h3 className="font-heading text-lg font-extrabold [font-stretch:82%]">
                                        {t("essentialGuidesTitle")}
                                    </h3>
                                    <Link
                                        href="/blog"
                                        className="text-xs font-bold text-primary hover:underline"
                                    >
                                        {t("viewAll")} &rarr;
                                    </Link>
                                </div>
                                <div className="space-y-3 text-xs">
                                    {guidePosts.map((post, idx) => (
                                        <Link
                                            key={post.slug}
                                            href={`/blog/${post.slug}`}
                                            className="flex items-start gap-2.5 group"
                                        >
                                            <span className="font-mono font-extrabold text-sm text-primary shrink-0">
                                                {String(idx + 1).padStart(2, "0")}
                                            </span>
                                            <div className="min-w-0">
                                                <div className="font-bold text-foreground group-hover:text-primary transition-colors line-clamp-2">
                                                    {post.title}
                                                </div>
                                                <div className="font-mono text-[10px] text-muted-foreground mt-0.5">
                                                    {tBlog("minRead", { minutes: post.readingTime })}
                                                </div>
                                            </div>
                                        </Link>
                                    ))}
                                </div>
                            </div>
                        )}
                    </div>
                </div>
            </div>
        </section>
    );
}
