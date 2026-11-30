"use client";

import * as React from "react";
import Image from "next/image";
import { useTranslations } from "next-intl";
import { BookOpen, Star, ArrowRight, Search, AlertTriangle, Rss, X } from "lucide-react";
import { Link } from "@/navigation";
import NewsTickerBar from "@/components/news/NewsTickerBar";
import Postmark from "@/components/brand/Postmark";
import { Button } from "@/components/ui/button";
import { isBreakingAlertActive } from "@/lib/blog-shared";
import type { UpcomingPostalHolidayInfo } from "@/lib/holidays";
import { cn } from "@/lib/utils";

export interface PublicNewsPost {
    slug: string;
    title: string;
    excerpt: string;
    date: string;
    readingTime: number;
    tags: string[];
    category: string;
    coverImage: string | null;
    featured: boolean;
    author?: string;
    sourceUrl?: string | null;
    sourceDomain?: string | null;
    availableLocales?: string[];
    breakingUntil?: string | null;
}

const FILTER_KEYS = ["ALL", "ALERT", "TARIFF", "NEWS", "GUIDE"] as const;
const PAGE_SIZE = 9;

const CATEGORY_CLASS: Record<string, string> = {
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

function BrandCoverArtwork({
    category,
    compact = false,
}: {
    category: string;
    compact?: boolean;
}) {
    const upper = (category || "GUIDE").toUpperCase();
    const bg =
        upper === "ALERT"
            ? "#1D4E9E"
            : upper === "TARIFF"
              ? "#15803D"
              : upper === "NEWS"
                ? "#B4161B"
                : "#372F28";

    return (
        <div
            className={cn(
                "w-full h-full flex items-center justify-center relative overflow-hidden",
                compact ? "p-2" : "p-5"
            )}
            style={{ backgroundColor: bg }}
        >
            <svg
                viewBox="0 0 220 140"
                className="w-full h-full max-h-full object-contain"
                aria-hidden="true"
            >
                <rect width="220" height="140" fill={bg} />
                <circle cx="175" cy="34" r="18" fill="#F5B700" opacity="0.9" />
                <rect x="26" y="42" width="96" height="58" rx="4" fill="#FFFDF8" opacity="0.95" />
                <path
                    d="M28 45 L74 75 L120 45"
                    fill="none"
                    stroke={bg}
                    strokeWidth="4"
                    strokeLinejoin="round"
                />
                <path
                    d="M128 84 L194 42"
                    stroke="#F5B700"
                    strokeWidth="3.5"
                    strokeDasharray="6 5"
                />
            </svg>
        </div>
    );
}

export default function NewsFeedClient({
    posts,
    holidayStatus,
}: {
    posts: PublicNewsPost[];
    holidayStatus?: UpcomingPostalHolidayInfo | null;
}) {
    const t = useTranslations("Blog");
    const tHome = useTranslations("Home");
    const [activeCategory, setActiveCategory] =
        React.useState<(typeof FILTER_KEYS)[number]>("ALL");
    const [searchQuery, setSearchQuery] = React.useState("");
    const [visibleCount, setVisibleCount] = React.useState(PAGE_SIZE);

    const activeBreakingAlerts = React.useMemo(() => {
        return posts.filter((p) =>
            isBreakingAlertActive({
                published: true,
                featured: p.featured,
                category: p.category,
                date: p.date,
                breakingUntil: p.breakingUntil ?? null,
            })
        );
    }, [posts]);

    const hasBreaking = activeBreakingAlerts.length > 0;

    // Sort by newest date for newsroom wire & chronological scan
    const chronologicalPosts = React.useMemo(
        () => [...posts].sort((a, b) => Date.parse(b.date) - Date.parse(a.date)),
        [posts]
    );

    const wireItems = React.useMemo(() => {
        const prioritized = [
            ...activeBreakingAlerts,
            ...chronologicalPosts.filter(
                (p) => !activeBreakingAlerts.some((b) => b.slug === p.slug)
            ),
        ];
        return prioritized.slice(0, 6);
    }, [activeBreakingAlerts, chronologicalPosts]);

    const normalizedQuery = searchQuery.trim().toLowerCase();

    const filteredPosts = React.useMemo(() => {
        return posts.filter((p) => {
            const catMatch =
                activeCategory === "ALL" || (p.category || "GUIDE") === activeCategory;
            if (!catMatch) return false;
            if (!normalizedQuery) return true;
            const haystack = `${p.title} ${p.excerpt} ${p.tags.join(" ")}`.toLowerCase();
            return haystack.includes(normalizedQuery);
        });
    }, [posts, activeCategory, normalizedQuery]);

    const leadPost = React.useMemo(() => {
        if (activeCategory !== "ALL" || normalizedQuery) return null;
        return (
            activeBreakingAlerts[0] ??
            posts.find((p) => p.featured) ??
            chronologicalPosts[0] ??
            null
        );
    }, [activeCategory, normalizedQuery, activeBreakingAlerts, posts, chronologicalPosts]);

    const isFrontPageMode = activeCategory === "ALL" && !normalizedQuery && Boolean(leadPost);

    const secondaryThreePosts = React.useMemo(() => {
        if (!isFrontPageMode || !leadPost) return [];
        return chronologicalPosts.filter((p) => p.slug !== leadPost.slug).slice(0, 3);
    }, [isFrontPageMode, leadPost, chronologicalPosts]);

    const lowerFeedAll = React.useMemo(() => {
        if (!isFrontPageMode || !leadPost) return filteredPosts;
        const used = new Set([leadPost.slug, ...secondaryThreePosts.map((p) => p.slug)]);
        const remaining = filteredPosts.filter((p) => !used.has(p.slug));
        return remaining.length > 0
            ? remaining
            : filteredPosts.filter((p) => p.slug !== leadPost.slug);
    }, [isFrontPageMode, leadPost, secondaryThreePosts, filteredPosts]);

    const lowerFeedPosts = lowerFeedAll.slice(0, visibleCount);
    const hasMore = lowerFeedPosts.length < lowerFeedAll.length;

    const mobileWirePosts = React.useMemo(() => {
        if (activeCategory === "ALL" && !normalizedQuery && leadPost) {
            return chronologicalPosts.filter((p) => p.slug !== leadPost.slug);
        }
        return filteredPosts;
    }, [activeCategory, normalizedQuery, leadPost, chronologicalPosts, filteredPosts]);

    const guidePosts = React.useMemo(() => {
        const guides = posts.filter((p) => (p.category || "GUIDE") === "GUIDE");
        return (guides.length > 0 ? guides : posts).slice(0, 4);
    }, [posts]);

    const categoryLabel = (cat: string) => {
        const upper = (cat || "GUIDE").toUpperCase();
        if (upper === "ALERT") return t("catAlert");
        if (upper === "TARIFF") return t("catTariff");
        if (upper === "NEWS") return t("catNews");
        return t("catGuide");
    };

    const filterLabel = (cat: (typeof FILTER_KEYS)[number]) => {
        if (cat === "ALL") return t("catAll");
        return categoryLabel(cat);
    };

    const formatDate = (iso: string) => {
        const ms = Date.parse(iso);
        if (Number.isNaN(ms)) return "";
        return new Date(ms).toLocaleDateString("en-US", {
            year: "numeric",
            month: "short",
            day: "numeric",
        });
    };

    return (
        <div className="min-h-[calc(100vh-4rem)] bg-background">
            {/* 1. Top Scrolling Latest Updates Wire (Both Mobile & Desktop) */}
            <NewsTickerBar
                variant="newsroom-wire"
                items={wireItems}
                hasBreaking={hasBreaking}
            />

            {/* ==================== 2. DESKTOP BROADSHEET NEWSROOM ==================== */}
            <div className="hidden md:block container mx-auto px-4 lg:px-6 py-8">
                {/* Broadsheet Newspaper Masthead */}
                <header>
                    <div className="border-t-2 border-b-2 border-foreground py-2 flex flex-wrap items-center justify-between gap-3 font-mono text-[11px] text-muted-foreground">
                        <div className="flex items-center gap-3">
                            <span>{t("editionVol")}</span>
                            {holidayStatus && (
                                <span className="inline-flex items-center gap-1.5 text-foreground font-bold">
                                    <span
                                        className={cn(
                                            "h-2 w-2 rounded-full",
                                            holidayStatus.isTodayHoliday ? "bg-primary" : "bg-secondary"
                                        )}
                                        aria-hidden="true"
                                    />
                                    {holidayStatus.isTodayHoliday
                                        ? t("serviceHoliday", { holiday: holidayStatus.todayName || "" })
                                        : t("serviceNormal")}
                                </span>
                            )}
                            {holidayStatus?.nextHoliday && (
                                <span>
                                    &middot; {t("nextHolidayLabel", {
                                        name: holidayStatus.nextHoliday.name,
                                        date: holidayStatus.nextHoliday.date,
                                    })}
                                </span>
                            )}
                        </div>

                        <div className="flex items-center gap-3">
                            <span className="hidden lg:inline font-bold text-foreground uppercase tracking-wider">
                                {t("editionLine")}
                            </span>
                            <a
                                href="/rss.xml"
                                target="_blank"
                                rel="noopener noreferrer"
                                className="tap inline-flex items-center gap-1.5 rounded border border-foreground/40 bg-card px-2 py-0.5 font-mono text-[10px] font-bold text-foreground hover:border-foreground hover:bg-secondary/35 transition-colors"
                            >
                                <Rss className="h-3 w-3 text-primary" aria-hidden="true" />
                                <span>{t("rssFeed")}</span>
                            </a>
                        </div>
                    </div>

                    <div className="py-5 border-b border-border flex flex-wrap items-end justify-between gap-4">
                        <div>
                            <p className="label-mono mb-1.5">{t("kicker")}</p>
                            <h1 className="display text-4xl lg:text-5xl font-extrabold">
                                {t("title")}
                            </h1>
                            <p className="text-sm text-muted-foreground mt-2 max-w-2xl">
                                {t("lede")}
                            </p>
                        </div>

                        <div className="flex items-center gap-2 rounded-lg border-2 border-foreground bg-card px-3 py-1.5">
                            <Search className="h-4 w-4 text-muted-foreground" aria-hidden="true" />
                            <input
                                type="search"
                                value={searchQuery}
                                onChange={(e) => {
                                    setSearchQuery(e.target.value);
                                    setVisibleCount(PAGE_SIZE);
                                }}
                                placeholder={t("searchPlaceholder")}
                                aria-label={t("searchPlaceholder")}
                                className="bg-transparent text-xs font-medium outline-none w-52 text-foreground placeholder:text-muted-foreground"
                            />
                            {searchQuery && (
                                <button
                                    type="button"
                                    onClick={() => setSearchQuery("")}
                                    aria-label="Clear search"
                                    className="text-muted-foreground hover:text-foreground"
                                >
                                    <X className="h-3.5 w-3.5" aria-hidden="true" />
                                </button>
                            )}
                        </div>
                    </div>

                    {/* Section Tabs */}
                    <div className="flex items-center gap-2 py-3 border-b-2 border-foreground overflow-x-auto scrollbar-hide">
                        {FILTER_KEYS.map((key) => {
                            const active = activeCategory === key;
                            return (
                                <button
                                    key={key}
                                    type="button"
                                    onClick={() => {
                                        setActiveCategory(key);
                                        setVisibleCount(PAGE_SIZE);
                                    }}
                                    className={cn(
                                        "tap shrink-0 rounded-sm border px-3.5 py-1.5 font-mono text-xs font-extrabold uppercase tracking-wider transition-colors cursor-pointer",
                                        active
                                            ? "border-foreground bg-foreground text-background"
                                            : "border-border bg-card text-foreground hover:border-foreground"
                                    )}
                                >
                                    {filterLabel(key)}
                                </button>
                            );
                        })}
                    </div>
                </header>

                {/* Broadsheet Front-Page Grid (Cols 1-7 Lead Story + Cols 8-12 Just In Wire) */}
                {isFrontPageMode && leadPost && (
                    <section className="grid grid-cols-12 gap-6 py-6 border-b-2 border-foreground">
                        {/* Cols 1-7: Lead Story */}
                        <article className="col-span-7 pr-6 border-r border-border flex flex-col justify-between">
                            <Link href={`/blog/${leadPost.slug}`} className="group block">
                                <div className="relative aspect-video w-full rounded-lg border-2 border-foreground overflow-hidden mb-4 bg-muted shadow-[3px_3px_0_0_hsl(var(--foreground))]">
                                    {leadPost.coverImage ? (
                                        <Image
                                            src={`${leadPost.coverImage.endsWith("/") ? leadPost.coverImage : `${leadPost.coverImage}/`}-/preview/1200x675/-/quality/smart/`}
                                            alt={leadPost.title}
                                            fill
                                            unoptimized
                                            className="object-cover transition-transform duration-300 group-hover:scale-[1.02]"
                                        />
                                    ) : (
                                        <BrandCoverArtwork category={leadPost.category} />
                                    )}
                                    {hasBreaking && activeBreakingAlerts[0]?.slug === leadPost.slug && (
                                        <span className="absolute top-3 left-3 rounded-sm border border-foreground bg-primary px-2.5 py-1 font-mono text-[11px] font-extrabold uppercase text-primary-foreground">
                                            {tHome("breakingBadge")}
                                        </span>
                                    )}
                                </div>

                                <div className="flex flex-wrap items-center gap-2 mb-2">
                                    <span
                                        className={cn(
                                            "rounded-sm border px-2 py-0.5 font-mono text-[10px] font-bold uppercase",
                                            CATEGORY_CLASS[leadPost.category] || CATEGORY_CLASS.GUIDE
                                        )}
                                    >
                                        {categoryLabel(leadPost.category)}
                                    </span>
                                    <span className="font-mono text-xs text-muted-foreground">
                                        {formatDate(leadPost.date)} &middot;{" "}
                                        {t("minRead", { minutes: leadPost.readingTime })}
                                    </span>
                                    {leadPost.availableLocales && leadPost.availableLocales.length > 1 && (
                                        <span className="inline-flex items-center gap-1 ml-auto">
                                            {leadPost.availableLocales.map((loc) => (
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

                                <h2 className="display text-3xl lg:text-4xl font-extrabold leading-[1.04] group-hover:text-primary transition-colors">
                                    {leadPost.title}
                                </h2>
                                <p className="mt-2.5 text-sm text-muted-foreground leading-relaxed line-clamp-3">
                                    {leadPost.excerpt}
                                </p>
                            </Link>

                            <div className="mt-4 pt-3 border-t border-border flex items-center justify-between text-xs font-bold">
                                <span className="font-mono text-muted-foreground">
                                    {leadPost.sourceDomain
                                        ? `${leadPost.sourceDomain} · `
                                        : ""}
                                    {leadPost.author || "Lanka Post Editorial"}
                                </span>
                                <Link
                                    href={`/blog/${leadPost.slug}`}
                                    className="text-primary inline-flex items-center gap-1 hover:underline"
                                >
                                    <span>{t("readMore")}</span>
                                    <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                                </Link>
                            </div>
                        </article>

                        {/* Cols 8-12: Scrollable Just In Wire */}
                        <aside className="col-span-5 flex flex-col min-w-0">
                            <div className="flex items-center justify-between pb-3 border-b-2 border-foreground">
                                <div className="flex items-center gap-2">
                                    {hasBreaking && (
                                        <span className="h-2.5 w-2.5 rounded-full bg-primary animate-pulse" aria-hidden="true" />
                                    )}
                                    <h2 className="font-heading text-lg font-extrabold uppercase tracking-tight">
                                        {t("justInTitle")}
                                    </h2>
                                </div>
                                <span className="font-mono text-[10px] text-muted-foreground uppercase">
                                    {t("scrollFeed")}
                                </span>
                            </div>

                            <div className="overflow-y-auto max-h-[420px] divide-y divide-border pr-1">
                                {chronologicalPosts.slice(0, 8).map((item) => (
                                    <Link
                                        key={item.slug}
                                        href={`/blog/${item.slug}`}
                                        className="block py-3 space-y-1 group"
                                    >
                                        <div className="flex items-center justify-between font-mono text-[10px]">
                                            <span
                                                className={cn(
                                                    "rounded-sm border px-1.5 py-0.5 font-bold uppercase",
                                                    CATEGORY_CLASS[item.category] || CATEGORY_CLASS.GUIDE
                                                )}
                                            >
                                                {categoryLabel(item.category)}
                                            </span>
                                            <span className="text-muted-foreground">
                                                {formatDate(item.date)}
                                            </span>
                                        </div>
                                        <h3 className="text-sm font-bold leading-snug text-foreground group-hover:text-primary transition-colors line-clamp-2">
                                            {item.title}
                                        </h3>
                                        <p className="text-xs text-muted-foreground line-clamp-2">
                                            {item.excerpt}
                                        </p>
                                    </Link>
                                ))}
                            </div>
                        </aside>
                    </section>
                )}

                {/* Secondary 3-Column Top Stories Strip */}
                {isFrontPageMode && secondaryThreePosts.length >= 3 && (
                    <section className="grid grid-cols-3 divide-x divide-border py-6 border-b-2 border-foreground">
                        {secondaryThreePosts.map((post, idx) => (
                            <Link
                                key={post.slug}
                                href={`/blog/${post.slug}`}
                                className={cn(
                                    "group block",
                                    idx === 0 ? "pr-5" : idx === 1 ? "px-5" : "pl-5"
                                )}
                            >
                                <span
                                    className={cn(
                                        "inline-block rounded-sm border px-2 py-0.5 font-mono text-[10px] font-bold uppercase",
                                        CATEGORY_CLASS[post.category] || CATEGORY_CLASS.GUIDE
                                    )}
                                >
                                    {categoryLabel(post.category)}
                                </span>
                                <h3 className="font-heading text-xl font-extrabold mt-2 leading-tight [font-stretch:84%] group-hover:text-primary transition-colors line-clamp-2">
                                    {post.title}
                                </h3>
                                <p className="text-xs text-muted-foreground mt-1.5 line-clamp-2 leading-relaxed">
                                    {post.excerpt}
                                </p>
                                <div className="font-mono text-[11px] text-muted-foreground mt-2">
                                    {formatDate(post.date)} &middot;{" "}
                                    {t("minRead", { minutes: post.readingTime })}
                                </div>
                            </Link>
                        ))}
                    </section>
                )}

                {/* Lower 12-Col Section: 8 Cols Filtered Bulletins + 4 Cols Sidebar */}
                <section className="grid grid-cols-12 gap-8 pt-6">
                    <div className="col-span-8">
                        <div className="flex items-center justify-between pb-3 border-b border-border mb-2">
                            <h2 className="font-heading text-2xl font-extrabold [font-stretch:82%]">
                                {t("allBulletinsTitle")}
                            </h2>
                            <span className="font-mono text-xs text-muted-foreground">
                                {lowerFeedAll.length}
                            </span>
                        </div>

                        {lowerFeedPosts.length > 0 ? (
                            <>
                                <div className="divide-y divide-border">
                                    {lowerFeedPosts.map((post) => (
                                        <Link
                                            key={post.slug}
                                            href={`/blog/${post.slug}`}
                                            className="group py-4 flex items-start gap-4"
                                        >
                                            <div className="relative w-32 h-20 rounded-md border border-foreground bg-muted shrink-0 overflow-hidden">
                                                {post.coverImage ? (
                                                    <Image
                                                        src={`${post.coverImage.endsWith("/") ? post.coverImage : `${post.coverImage}/`}-/preview/400x260/-/quality/smart/`}
                                                        alt={post.title}
                                                        fill
                                                        unoptimized
                                                        className="object-cover transition-transform duration-300 group-hover:scale-[1.04]"
                                                    />
                                                ) : (
                                                    <BrandCoverArtwork category={post.category} compact />
                                                )}
                                            </div>

                                            <div className="min-w-0 flex-1">
                                                <div className="flex flex-wrap items-center gap-2 mb-1">
                                                    <span
                                                        className={cn(
                                                            "rounded-sm border px-2 py-0.5 font-mono text-[10px] font-bold uppercase",
                                                            CATEGORY_CLASS[post.category] ||
                                                                CATEGORY_CLASS.GUIDE
                                                        )}
                                                    >
                                                        {categoryLabel(post.category)}
                                                    </span>
                                                    {post.featured && (
                                                        <span className="inline-flex items-center gap-0.5 font-mono text-[10px] font-bold uppercase text-primary">
                                                            <Star className="h-3 w-3 fill-current" aria-hidden="true" />
                                                            {t("pinned")}
                                                        </span>
                                                    )}
                                                    <span className="font-mono text-[11px] text-muted-foreground">
                                                        {formatDate(post.date)} &middot;{" "}
                                                        {t("minRead", { minutes: post.readingTime })}
                                                    </span>
                                                    {post.sourceDomain && (
                                                        <span className="font-mono text-[10px] text-muted-foreground">
                                                            &middot; {post.sourceDomain}
                                                        </span>
                                                    )}
                                                    {post.availableLocales && post.availableLocales.length > 1 && (
                                                        <span className="inline-flex items-center gap-1 ml-auto">
                                                            {post.availableLocales.map((loc) => (
                                                                <span
                                                                    key={loc}
                                                                    className="rounded border border-border bg-background px-1 py-0.5 font-mono text-[9px] font-bold"
                                                                >
                                                                    {LOCALE_CHIP[loc] || loc.toUpperCase()}
                                                                </span>
                                                            ))}
                                                        </span>
                                                    )}
                                                </div>
                                                <h3 className="font-heading text-lg font-extrabold leading-snug [font-stretch:84%] group-hover:text-primary transition-colors line-clamp-2">
                                                    {post.title}
                                                </h3>
                                                <p className="text-xs text-muted-foreground mt-1 line-clamp-2 leading-relaxed">
                                                    {post.excerpt}
                                                </p>
                                            </div>
                                        </Link>
                                    ))}
                                </div>
                                {hasMore && (
                                    <div className="pt-4 flex justify-center">
                                        <button
                                            type="button"
                                            onClick={() => setVisibleCount((c) => c + PAGE_SIZE)}
                                            className="tap rounded-md border-2 border-foreground bg-card px-5 py-2.5 font-mono text-xs font-extrabold uppercase tracking-wider shadow-[3px_3px_0_0_hsl(var(--foreground))] hover:bg-secondary/30 transition-colors cursor-pointer"
                                        >
                                            {t("loadMore")} ({lowerFeedAll.length - lowerFeedPosts.length})
                                        </button>
                                    </div>
                                )}
                            </>
                        ) : (
                            <div className="text-center py-14 bg-card rounded-md border-2 border-dashed border-foreground/30 mt-4">
                                <BookOpen className="w-10 h-10 text-muted-foreground mx-auto mb-3" />
                                <h3 className="font-heading text-xl font-extrabold mb-1">
                                    {t("noArticles")}
                                </h3>
                                <p className="text-sm text-muted-foreground">{t("noArticlesBody")}</p>
                            </div>
                        )}
                    </div>

                    {/* Right 4 Cols Sidebar */}
                    <aside className="col-span-4 space-y-5">
                        {hasBreaking ? (
                            <div className="rounded-lg border-2 border-primary bg-card p-4 shadow-[3px_3px_0_0_hsl(var(--foreground))]">
                                <div className="flex items-center gap-2 mb-3">
                                    <AlertTriangle className="h-4 w-4 text-primary" aria-hidden="true" />
                                    <h3 className="font-mono text-xs font-extrabold uppercase tracking-wider text-primary">
                                        {t("activeAlertsTitle")} ({activeBreakingAlerts.length})
                                    </h3>
                                </div>
                                <div className="space-y-2.5 text-xs">
                                    {activeBreakingAlerts.map((alert) => (
                                        <Link
                                            key={alert.slug}
                                            href={`/blog/${alert.slug}`}
                                            className="block pb-2.5 border-b border-border last:border-b-0 last:pb-0 hover:text-primary transition-colors"
                                        >
                                            <div className="font-bold leading-snug">{alert.title}</div>
                                            <div className="font-mono text-[10px] text-muted-foreground mt-0.5">
                                                {formatDate(alert.date)}
                                            </div>
                                        </Link>
                                    ))}
                                </div>
                            </div>
                        ) : (
                            <div className="rounded-lg border border-border bg-card p-4 text-xs text-muted-foreground">
                                <span className="font-mono text-[10px] font-bold uppercase tracking-wider text-foreground block mb-1">
                                    {t("serviceStatusTitle")}
                                </span>
                                {t("noBreakingStatus")}
                            </div>
                        )}

                        {guidePosts.length > 0 && (
                            <div className="rounded-lg border-2 border-foreground bg-card p-4">
                                <h3 className="font-heading text-lg font-extrabold pb-2 mb-3 border-b border-border [font-stretch:82%]">
                                    {tHome("essentialGuidesTitle")}
                                </h3>
                                <div className="space-y-2.5 text-xs">
                                    {guidePosts.map((guide, idx) => (
                                        <Link
                                            key={guide.slug}
                                            href={`/blog/${guide.slug}`}
                                            className="flex gap-2.5 group"
                                        >
                                            <span className="font-mono font-extrabold text-primary shrink-0">
                                                {String(idx + 1).padStart(2, "0")}
                                            </span>
                                            <span className="font-semibold text-foreground group-hover:text-primary transition-colors line-clamp-2">
                                                {guide.title}
                                            </span>
                                        </Link>
                                    ))}
                                </div>
                            </div>
                        )}

                        <div className="rounded-lg border-2 border-foreground bg-card p-4 shadow-[3px_3px_0_0_hsl(var(--foreground))] overflow-hidden">
                            <div className="airmail-stripe -mx-4 -mt-4 mb-3 h-1.5" aria-hidden="true" />
                            <div className="flex items-start justify-between gap-2">
                                <h3 className="font-heading text-xl font-extrabold [font-stretch:82%]">
                                    {tHome("ratesTitle")}
                                </h3>
                                <Postmark code="LKR" size="sm" tone="red" rotate={-10} />
                            </div>
                            <p className="text-xs text-muted-foreground mt-1 mb-3 leading-relaxed">
                                {tHome("ratesBody")}
                            </p>
                            <Button asChild size="sm" className="w-full">
                                <Link href="/calculator">{tHome("ratesCta")}</Link>
                            </Button>
                        </div>
                    </aside>
                </section>
            </div>

            {/* ==================== 3. MOBILE NEWS-APP LAYOUT ==================== */}
            <div className="md:hidden pb-8">
                {/* Compact Dateline + Editorial Underline Tabs */}
                <div className="px-4 pt-3 border-b border-border bg-background sticky top-[52px] z-20">
                    <div className="flex items-center justify-between font-mono text-[10px] text-muted-foreground mb-1.5 gap-2">
                        <span className="truncate">
                            {holidayStatus?.isTodayHoliday
                                ? t("serviceHoliday", { holiday: holidayStatus.todayName || "" })
                                : t("kicker")}
                        </span>
                        <div className="flex items-center gap-2 shrink-0">
                            <a
                                href="/rss.xml"
                                target="_blank"
                                rel="noopener noreferrer"
                                aria-label={t("rssFeed")}
                                className="inline-flex items-center gap-1 font-bold text-foreground"
                            >
                                <Rss className="h-3 w-3 text-primary" aria-hidden="true" />
                                <span>RSS</span>
                            </a>
                            <span className="font-bold text-primary uppercase">
                                {hasBreaking ? t("wireLiveMobile") : t("wireUpdatesMobile")}
                            </span>
                        </div>
                    </div>
                    <div className="flex items-center gap-4 overflow-x-auto scrollbar-hide text-xs font-bold">
                        {FILTER_KEYS.map((key) => {
                            const active = activeCategory === key;
                            return (
                                <button
                                    key={key}
                                    type="button"
                                    onClick={() => setActiveCategory(key)}
                                    className={cn(
                                        "pb-2.5 border-b-2 whitespace-nowrap transition-colors",
                                        active
                                            ? "border-primary text-foreground"
                                            : "border-transparent text-muted-foreground"
                                    )}
                                >
                                    {filterLabel(key)}
                                </button>
                            );
                        })}
                    </div>
                </div>

                {/* Full-Bleed Top Story Card (in All view) */}
                {activeCategory === "ALL" && !normalizedQuery && leadPost && (
                    <Link
                        href={`/blog/${leadPost.slug}`}
                        className="block border-b-2 border-foreground bg-card"
                    >
                        <div className="relative aspect-video w-full bg-muted overflow-hidden">
                            {leadPost.coverImage ? (
                                <Image
                                    src={`${leadPost.coverImage.endsWith("/") ? leadPost.coverImage : `${leadPost.coverImage}/`}-/preview/900x500/-/quality/smart/`}
                                    alt={leadPost.title}
                                    fill
                                    unoptimized
                                    className="object-cover"
                                />
                            ) : (
                                <BrandCoverArtwork category={leadPost.category} />
                            )}
                            {hasBreaking && activeBreakingAlerts[0]?.slug === leadPost.slug && (
                                <span className="absolute top-3 left-3 rounded-sm bg-primary px-2 py-0.5 font-mono text-[10px] font-extrabold uppercase text-primary-foreground">
                                    {tHome("breakingBadge")}
                                </span>
                            )}
                        </div>
                        <div className="p-4">
                            <div className="font-mono text-[10px] font-bold uppercase text-primary mb-1">
                                {categoryLabel(leadPost.category)} &middot; {formatDate(leadPost.date)}
                            </div>
                            <h2 className="display text-2xl font-extrabold leading-tight">
                                {leadPost.title}
                            </h2>
                            <p className="text-xs text-muted-foreground mt-1.5 leading-relaxed line-clamp-2">
                                {leadPost.excerpt}
                            </p>
                        </div>
                    </Link>
                )}

                {/* Compact News-Wire List */}
                <div className="px-4 pt-4">
                    <div className="flex items-center justify-between mb-2">
                        <h2 className="font-mono text-[11px] font-extrabold uppercase tracking-wider text-muted-foreground">
                            {t("latestUpdatesMobile")}
                        </h2>
                        <span className="font-mono text-[10px] text-muted-foreground">
                            {mobileWirePosts.length}
                        </span>
                    </div>

                    {mobileWirePosts.length > 0 ? (
                        <div className="divide-y divide-border">
                            {mobileWirePosts.map((post) => (
                                <Link
                                    key={post.slug}
                                    href={`/blog/${post.slug}`}
                                    className="tap py-3 flex items-center gap-3"
                                >
                                    <div className="min-w-0 flex-1">
                                        <div className="flex items-center gap-1.5 mb-1">
                                            <span
                                                className={cn(
                                                    "rounded-sm border px-1.5 py-0.5 font-mono text-[9px] font-bold uppercase",
                                                    CATEGORY_CLASS[post.category] ||
                                                        CATEGORY_CLASS.GUIDE
                                                )}
                                            >
                                                {categoryLabel(post.category)}
                                            </span>
                                            <span className="font-mono text-[10px] text-muted-foreground">
                                                {formatDate(post.date)}
                                            </span>
                                        </div>
                                        <h3 className="text-sm font-extrabold leading-snug line-clamp-2 text-foreground">
                                            {post.title}
                                        </h3>
                                    </div>
                                    <div className="relative w-[68px] h-[68px] rounded-lg border border-border bg-muted shrink-0 overflow-hidden">
                                        {post.coverImage ? (
                                            <Image
                                                src={`${post.coverImage.endsWith("/") ? post.coverImage : `${post.coverImage}/`}-/preview/200x200/-/quality/smart/`}
                                                alt={post.title}
                                                fill
                                                unoptimized
                                                className="object-cover"
                                            />
                                        ) : (
                                            <BrandCoverArtwork category={post.category} compact />
                                        )}
                                    </div>
                                </Link>
                            ))}
                        </div>
                    ) : (
                        <div className="text-center py-12 bg-card rounded-xl border border-dashed border-border mt-2">
                            <BookOpen className="w-8 h-8 text-muted-foreground mx-auto mb-2" />
                            <h3 className="font-heading text-lg font-extrabold mb-1">
                                {t("noArticles")}
                            </h3>
                            <p className="text-xs text-muted-foreground">{t("noArticlesBody")}</p>
                        </div>
                    )}
                </div>

                {/* Essential Guides Horizontal Snap Carousel */}
                {guidePosts.length > 0 && activeCategory !== "GUIDE" && (
                    <div className="pt-5 pl-4">
                        <div className="flex items-center justify-between pr-4 mb-2.5">
                            <h2 className="font-heading text-lg font-extrabold [font-stretch:82%]">
                                {tHome("essentialGuidesTitle")}
                            </h2>
                            <button
                                type="button"
                                onClick={() => setActiveCategory("GUIDE")}
                                className="font-mono text-[10px] font-bold text-primary"
                            >
                                {tHome("viewAll")} &rarr;
                            </button>
                        </div>
                        <div className="flex gap-3 overflow-x-auto scrollbar-hide snap-carousel pr-4">
                            {guidePosts.map((guide) => (
                                <Link
                                    key={guide.slug}
                                    href={`/blog/${guide.slug}`}
                                    className="tap shrink-0 w-56 rounded-xl border border-border bg-card p-3 shadow-[var(--shadow-elev-1)]"
                                >
                                    <span className="rounded-sm bg-muted px-1.5 py-0.5 font-mono text-[9px] font-bold uppercase text-foreground">
                                        {t("catGuide")}
                                    </span>
                                    <div className="text-xs font-extrabold mt-1.5 leading-snug line-clamp-2 text-foreground">
                                        {guide.title}
                                    </div>
                                    <div className="font-mono text-[10px] text-muted-foreground mt-1.5">
                                        {t("minRead", { minutes: guide.readingTime })}
                                    </div>
                                </Link>
                            ))}
                        </div>
                    </div>
                )}
            </div>
        </div>
    );
}
