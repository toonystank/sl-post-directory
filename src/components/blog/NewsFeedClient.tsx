"use client";

import * as React from "react";
import Image from "next/image";
import { useLocale, useTranslations } from "next-intl";
import { BookOpen, Star, ArrowRight, Search, Rss, X } from "lucide-react";
import { Link } from "@/navigation";
import BlogCard from "@/components/BlogCard";
import {
    getColomboTimeParts,
    getUpcomingPostalHoliday,
    type UpcomingPostalHolidayInfo,
} from "@/lib/holidays";
import { cn } from "@/lib/utils";

const holidayListeners = new Set<() => void>();
let holidayIntervalId: ReturnType<typeof setInterval> | null = null;

function subscribeToHolidayTick(listener: () => void): () => void {
    holidayListeners.add(listener);
    if (!holidayIntervalId && typeof window !== "undefined") {
        holidayIntervalId = setInterval(() => {
            for (const fn of holidayListeners) fn();
        }, 300_000);
    }
    return () => {
        holidayListeners.delete(listener);
        if (holidayListeners.size === 0 && holidayIntervalId) {
            clearInterval(holidayIntervalId);
            holidayIntervalId = null;
        }
    };
}

function getHolidayDaySnapshot(): string {
    return getColomboTimeParts().todayKey;
}

function getHolidayServerSnapshot(): null {
    return null;
}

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
    sourceDomain?: string | null;
    availableLocales?: string[];
}

const FILTER_KEYS = ["ALL", "ALERT", "TARIFF", "NEWS", "GUIDE"] as const;
const PAGE_SIZE = 9;
const LOCALE_CHIP: Record<string, string> = {
    en: "EN",
    si: "සිං",
    ta: "த",
};

export default function NewsFeedClient({
    posts,
    holidayStatus,
}: {
    posts: PublicNewsPost[];
    holidayStatus?: UpcomingPostalHolidayInfo | null;
}) {
    const locale = useLocale();
    const t = useTranslations("Blog");
    const [activeCategory, setActiveCategory] = React.useState<(typeof FILTER_KEYS)[number]>("ALL");
    const [query, setQuery] = React.useState("");
    const [visibleCount, setVisibleCount] = React.useState(PAGE_SIZE);
    const colomboTodayKey = React.useSyncExternalStore(
        subscribeToHolidayTick,
        getHolidayDaySnapshot,
        getHolidayServerSnapshot
    );
    const clientHolidayStatus = React.useMemo(() => {
        if (holidayStatus !== undefined || colomboTodayKey === null) {
            return null;
        }
        return getUpcomingPostalHoliday(locale);
    }, [holidayStatus, colomboTodayKey, locale]);
    const resolvedHolidayStatus = holidayStatus ?? clientHolidayStatus;

    const normalizedQuery = query.trim().toLowerCase();

    const filteredPosts = React.useMemo(() => {
        return posts.filter((p) => {
            if (activeCategory !== "ALL" && (p.category || "GUIDE") !== activeCategory) {
                return false;
            }
            if (!normalizedQuery) return true;
            const haystack = `${p.title} ${p.excerpt} ${p.tags.join(" ")}`.toLowerCase();
            return haystack.includes(normalizedQuery);
        });
    }, [posts, activeCategory, normalizedQuery]);

    const featuredPost =
        activeCategory === "ALL" && !normalizedQuery
            ? filteredPosts.find((p) => p.featured) ?? null
            : null;
    const allGridPosts = featuredPost
        ? filteredPosts.filter((p) => p.slug !== featuredPost.slug)
        : filteredPosts;
    const visibleGridPosts = allGridPosts.slice(0, visibleCount);
    const hasMore = visibleGridPosts.length < allGridPosts.length;

    const categoryLabel = (cat: string) => {
        if (cat === "ALL") return t("catAll");
        if (cat === "ALERT") return t("catAlert");
        if (cat === "TARIFF") return t("catTariff");
        if (cat === "NEWS") return t("catNews");
        return t("catGuide");
    };

    return (
        <div className="space-y-6">
            {/* Live Postal Operations & Holiday Strip + RSS */}
            <div className="rounded-xl border border-border bg-card px-3.5 py-2.5 flex flex-wrap items-center justify-between gap-2 text-xs shadow-[var(--shadow-elev-1)]">
                <div className="flex flex-wrap items-center gap-2 font-mono">
                    {resolvedHolidayStatus?.isTodayHoliday ? (
                        <span className="inline-flex items-center gap-1.5 font-bold text-primary">
                            <span className="h-2 w-2 rounded-full bg-primary" aria-hidden="true" />
                            {t("serviceHoliday", { holiday: resolvedHolidayStatus.todayName || "" })}
                        </span>
                    ) : (
                        <span className="inline-flex items-center gap-1.5 font-bold text-foreground">
                            <span className="h-2 w-2 rounded-full bg-secondary" aria-hidden="true" />
                            {t("serviceNormal")}
                        </span>
                    )}
                    {resolvedHolidayStatus?.nextHoliday && (
                        <span className="text-muted-foreground">
                            · {t("nextHolidayLabel", {
                                name: resolvedHolidayStatus.nextHoliday.name,
                                date: resolvedHolidayStatus.nextHoliday.date,
                            })}
                        </span>
                    )}
                </div>

                <a
                    href="/rss.xml"
                    target="_blank"
                    rel="noopener noreferrer"
                    className="tap inline-flex items-center gap-1.5 rounded-md border border-foreground/40 bg-background px-2.5 py-1 font-mono text-[11px] font-bold hover:border-foreground hover:bg-secondary/35 transition-colors"
                >
                    <Rss className="h-3.5 w-3.5 text-primary" aria-hidden="true" />
                    <span>{t("rssFeed")}</span>
                </a>
            </div>

            {/* Category Filter Strip + Search */}
            <div className="flex flex-col md:flex-row md:items-center justify-between gap-3">
                <div className="flex gap-2 overflow-x-auto scrollbar-hide snap-carousel pb-1 md:pb-0">
                    {FILTER_KEYS.map((key) => (
                        <button
                            key={key}
                            type="button"
                            onClick={() => {
                                setActiveCategory(key);
                                setVisibleCount(PAGE_SIZE);
                            }}
                            className={cn(
                                "tap shrink-0 min-h-[42px] rounded-md border-2 px-3.5 text-xs font-extrabold whitespace-nowrap transition-colors",
                                activeCategory === key
                                    ? "border-foreground bg-foreground text-background"
                                    : "border-border bg-card text-foreground hover:border-foreground"
                            )}
                        >
                            {categoryLabel(key)}
                        </button>
                    ))}
                </div>

                <div className="relative w-full md:w-72 shrink-0">
                    <Search
                        className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-muted-foreground"
                        aria-hidden="true"
                    />
                    <input
                        type="search"
                        value={query}
                        onChange={(e) => {
                            setQuery(e.target.value);
                            setVisibleCount(PAGE_SIZE);
                        }}
                        placeholder={t("searchPlaceholder")}
                        aria-label={t("searchPlaceholder")}
                        className="h-[42px] w-full rounded-md border-2 border-border bg-card pl-9 pr-8 text-sm font-medium focus:border-foreground focus:outline-none"
                    />
                    {query && (
                        <button
                            type="button"
                            onClick={() => setQuery("")}
                            aria-label="Clear search"
                            className="absolute right-2.5 top-1/2 -translate-y-1/2 text-muted-foreground hover:text-foreground"
                        >
                            <X className="h-4 w-4" aria-hidden="true" />
                        </button>
                    )}
                </div>
            </div>

            {featuredPost && (
                <Link
                    href={`/blog/${featuredPost.slug}`}
                    className="tap group block rounded-md border-2 border-foreground bg-card overflow-hidden shadow-[4px_4px_0_0_hsl(var(--foreground))] hover:-translate-y-0.5 transition-transform"
                >
                    <div className="grid grid-cols-1 lg:grid-cols-12">
                        {featuredPost.coverImage && (
                            <div className="relative aspect-video lg:aspect-auto lg:col-span-5 bg-muted border-b lg:border-b-0 lg:border-r border-border">
                                <Image
                                    src={`${featuredPost.coverImage.endsWith("/") ? featuredPost.coverImage : `${featuredPost.coverImage}/`}-/preview/1000x600/-/quality/smart/`}
                                    alt={featuredPost.title}
                                    fill
                                    unoptimized
                                    className="object-cover"
                                />
                            </div>
                        )}
                        <div className={cn("p-5 sm:p-7 flex flex-col justify-between gap-4", featuredPost.coverImage ? "lg:col-span-7" : "lg:col-span-12")}>
                            <div className="space-y-2.5">
                                <div className="flex flex-wrap items-center gap-2">
                                    <span
                                        className={cn(
                                            "rounded-sm border px-2 py-0.5 font-mono text-[11px] font-bold uppercase",
                                            featuredPost.category === "ALERT"
                                                ? "border-foreground bg-primary text-primary-foreground"
                                                : "border-foreground bg-secondary text-secondary-foreground"
                                        )}
                                    >
                                        {categoryLabel(featuredPost.category)}
                                    </span>
                                    <span className="inline-flex items-center gap-1 font-mono text-[11px] font-bold uppercase text-primary">
                                        <Star className="h-3.5 w-3.5 fill-current" aria-hidden="true" />
                                        {t("pinned")}
                                    </span>
                                    {featuredPost.sourceDomain && (
                                        <span className="rounded-sm border border-border bg-background px-2 py-0.5 font-mono text-[11px] text-muted-foreground">
                                            {featuredPost.sourceDomain}
                                        </span>
                                    )}
                                    {(featuredPost.availableLocales?.length ?? 0) > 1 && (
                                        <span className="ml-auto inline-flex items-center gap-1 font-mono text-[11px] font-bold text-muted-foreground">
                                            {featuredPost.availableLocales!.map((loc) => (
                                                <span key={loc} className="rounded border border-border bg-background px-1.5 py-px">
                                                    {LOCALE_CHIP[loc] || loc.toUpperCase()}
                                                </span>
                                            ))}
                                        </span>
                                    )}
                                </div>
                                <h2 className="display text-2xl sm:text-3xl group-hover:text-primary transition-colors">
                                    {featuredPost.title}
                                </h2>
                                <p className="text-sm sm:text-base text-muted-foreground leading-relaxed">
                                    {featuredPost.excerpt}
                                </p>
                            </div>
                            <div className="flex items-center justify-between border-t border-border pt-3 font-mono text-xs text-muted-foreground">
                                <span>
                                    {new Date(featuredPost.date).toLocaleDateString("en-US", {
                                        year: "numeric",
                                        month: "short",
                                        day: "numeric",
                                    })}{" "}
                                    &middot; {t("minRead", { minutes: featuredPost.readingTime })}
                                </span>
                                <span className="font-bold text-primary inline-flex items-center gap-1">
                                    <span>{t("readMore")}</span>
                                    <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                                </span>
                            </div>
                        </div>
                    </div>
                </Link>
            )}

            {visibleGridPosts.length > 0 ? (
                <>
                    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
                        {visibleGridPosts.map((post) => (
                            <BlogCard
                                key={post.slug}
                                slug={post.slug}
                                title={post.title}
                                excerpt={post.excerpt}
                                date={post.date}
                                readingTime={post.readingTime}
                                tags={post.tags}
                                category={post.category}
                                coverImage={post.coverImage}
                                featured={post.featured}
                                sourceDomain={post.sourceDomain}
                                availableLocales={post.availableLocales}
                            />
                        ))}
                    </div>

                    {hasMore && (
                        <div className="flex justify-center pt-2">
                            <button
                                type="button"
                                onClick={() => setVisibleCount((prev) => prev + PAGE_SIZE)}
                                className="tap min-h-[44px] rounded-md border-2 border-foreground bg-card px-5 py-2 text-sm font-bold shadow-[2px_2px_0_0_hsl(var(--foreground))] hover:bg-secondary/35 transition-colors"
                            >
                                {t("loadMore")}
                            </button>
                        </div>
                    )}
                </>
            ) : !featuredPost ? (
                <div className="text-center py-16 bg-card rounded-md border-2 border-dashed border-foreground/30">
                    <BookOpen className="w-10 h-10 text-muted-foreground mx-auto mb-3" />
                    <h3 className="font-heading text-xl font-extrabold [font-stretch:82%] mb-1">
                        {t("noArticles")}
                    </h3>
                    <p className="text-sm text-muted-foreground">{t("noArticlesBody")}</p>
                </div>
            ) : null}
        </div>
    );
}
