"use client";

import * as React from "react";
import { useLocale, useTranslations } from "next-intl";
import { m } from "motion/react";
import { Link, useRouter } from "@/navigation";
import {
    ArrowRight,
    Banknote,
    BookOpen,
    FolderOpen,
    Mail,
    Newspaper,
    Package,
    Plane,
    Route,
    Truck,
} from "lucide-react";
import { cn } from "@/lib/utils";
import { HeroBackgroundFlyby, HeroPostalCluster, useHeroIdleScene } from "./HeroPostalScene";
import PillarBox from "@/components/brand/PillarBox";
import Postmark from "@/components/brand/Postmark";
import SearchBar from "./SearchBar";
import { triggerHaptic } from "@/lib/haptics";
import { useStaffStation } from "@/context/StaffStationContext";
import { getNextHoliday, getPostOfficeStatus } from "@/lib/holidays";
import { SearchMode } from "./types";

interface HomeHeroProps {
    /** Optional controlled search bar element */
    search?: React.ReactNode;
    searchMode?: SearchMode;
    onModeChange?: (mode: SearchMode) => void;
    total?: number;
    divisionCount?: number;
    activeQuery?: string;
    searchRef?: React.Ref<HTMLDivElement>;
}

const TRACKING_HISTORY_KEY = "lpd_tracking_history_v1";
const TERMINAL_STATUSES = new Set(["delivered", "settled", "returned", "not_found", "error"]);
const QUICK_LETTERS = ["A", "B", "C", "D", "E", "G", "H", "J", "K", "M", "N", "P", "R", "S", "T", "W"];
const DESKTOP_QUICK_CHIPS = [
    "Colombo 00100",
    "500g to UK",
    "COD 4500",
    "Jaffna HPO",
];

/** Segmented "Name | Area" control, printed-form style. */
export function ModeToggle({
    searchMode,
    onModeChange,
    className,
}: {
    searchMode: SearchMode;
    onModeChange: (m: SearchMode) => void;
    className?: string;
}) {
    const t = useTranslations("Search");
    const toggleId = React.useId();
    return (
        <div
            role="radiogroup"
            aria-label={t("searchBy")}
            className={cn(
                "inline-flex rounded-md border-[1.5px] border-foreground p-0.5 text-sm font-semibold",
                className
            )}
        >
            {(["name", "division"] as const).map((mode) => {
                const active = searchMode === mode;
                return (
                    <button
                        key={mode}
                        type="button"
                        role="radio"
                        aria-checked={active}
                        onClick={() => onModeChange(mode)}
                        className={cn(
                            "tap relative rounded-[4px] px-3 py-1.5 transition-colors",
                            active ? "text-background" : "text-muted-foreground hover:text-foreground"
                        )}
                    >
                        {active && (
                            <m.span
                                layoutId={`mode-pill-${toggleId}`}
                                transition={{ type: "spring", stiffness: 460, damping: 34 }}
                                className="absolute inset-0 rounded-[4px] bg-foreground"
                                aria-hidden="true"
                            />
                        )}
                        <span className="relative z-10">
                            {mode === "name" ? t("modeName") : t("modeArea")}
                        </span>
                    </button>
                );
            })}
        </div>
    );
}

export default function HomeHero({
    search,
    searchMode: controlledMode,
    total = 4036,
    divisionCount = 26,
    activeQuery,
    searchRef,
}: HomeHeroProps) {
    const t = useTranslations("Home");
    const tStatus = useTranslations("Status");
    const locale = useLocale();
    const isIndic = locale === "si" || locale === "ta";
    const router = useRouter();
    const { station, hydrated: stationHydrated } = useStaffStation();
    const activeStation = stationHydrated ? station : null;
    const formattedCount = total.toLocaleString("en-US");
    const stationDisplay = activeStation
        ? `${activeStation.name}${activeStation.shortCode ? ` [${activeStation.shortCode}]` : ""}`
        : "";
    const stationKickerLabel = activeStation
        ? `${activeStation.name}${activeStation.postalCode ? ` (${activeStation.postalCode})` : ""}`
        : "";
    const secondStampCode = activeStation?.postalCode || "20000";
    const secondStampLabel = activeStation
        ? activeStation.name.toUpperCase().slice(0, 14)
        : "KANDY";

    const [localQuery, setLocalQuery] = React.useState("");
    const [localMode] = React.useState<SearchMode>("name");
    const [workbenchTab, setWorkbenchTab] = React.useState<"rates" | "track" | "directory">("rates");
    const [trackInput, setTrackInput] = React.useState("");
    const [recentParcel, setRecentParcel] = React.useState<{
        barcode: string;
        statusLabel: string;
    } | null>(null);
    const [statusInfo, setStatusInfo] = React.useState<{
        status: string;
        label: string;
        holidayName?: string;
        nextHoliday?: { name: string; date: string; daysUntil: number } | null;
    } | null>(null);

    const localSearchContainerRef = React.useRef<HTMLDivElement>(null);
    const desktopSearchContainerRef = React.useRef<HTMLDivElement>(null);
    const desktopSearchInputRef = React.useRef<HTMLInputElement>(null);
    const heroSectionRef = React.useRef<HTMLElement>(null);
    const activeIdleScene = useHeroIdleScene(heroSectionRef);

    const effectiveMode = controlledMode ?? localMode;
    const effectiveQuery = activeQuery ?? localQuery;

    React.useEffect(() => {
        const s = getPostOfficeStatus(locale);
        const nextHoliday = getNextHoliday(locale);
        setStatusInfo({ ...s, nextHoliday });

        try {
            const raw = window.localStorage.getItem(TRACKING_HISTORY_KEY);
            if (!raw) return;
            const parsed = JSON.parse(raw) as Array<{
                barcode?: string;
                statusLabel?: string;
                statusCategory?: string;
            }>;
            if (!Array.isArray(parsed)) return;
            const valid = parsed.filter((e) => e?.barcode && e?.statusLabel);
            if (valid.length === 0) return;
            const chosen =
                valid.find((e) => e.statusCategory && !TERMINAL_STATUSES.has(e.statusCategory)) ??
                valid[0];
            setRecentParcel({
                barcode: String(chosen.barcode),
                statusLabel: String(chosen.statusLabel),
            });
        } catch {
            // ignore storage errors
        }
    }, [locale]);

    const navigateToBrowse = (q: string, mode: SearchMode) => {
        const trimmed = q.trim();
        const params = new URLSearchParams();
        if (trimmed) params.set("q", trimmed);
        if (mode !== "name") params.set("mode", mode);
        const qs = params.toString();
        router.push(qs ? `/browse?${qs}` : "/browse");
    };

    const handleQuickTrackSubmit = (e: React.FormEvent) => {
        e.preventDefault();
        const trimmed = trackInput.trim().toUpperCase();
        if (!trimmed) {
            router.push("/track");
            return;
        }
        router.push(`/track?q=${encodeURIComponent(trimmed)}`);
    };

    const statusBadgeText = React.useMemo(() => {
        if (!statusInfo) return null;
        if (statusInfo.status === "open") return `${tStatus("open")} (08:30–16:30)`;
        if (statusInfo.status === "counter-only") return tStatus("counterOnly");
        if (statusInfo.status === "holiday") return statusInfo.holidayName || tStatus("holiday");
        return tStatus("closed");
    }, [statusInfo, tStatus]);

    return (
        <section
            ref={heroSectionRef}
            className="relative overflow-x-clip border-b border-border/80 md:border-b-2 md:border-foreground md:paper-grain"
        >
            <HeroBackgroundFlyby activeScene={activeIdleScene} />

            {/* ==================== MOBILE HERO (100% PRESERVED) ==================== */}
            <div className="md:hidden container relative z-10 mx-auto px-4">
                <div className="grid items-start gap-3 pt-2 pb-2">
                    <div className="min-w-0">
                        <div className="flex items-start justify-between gap-2">
                            <div className="min-w-0 flex-1 pt-0.5">
                                <p
                                    className={cn(
                                        "font-mono font-bold uppercase tracking-wider text-primary mb-1",
                                        isIndic ? "text-[9.5px]" : "text-[10px]"
                                    )}
                                >
                                    {activeStation
                                        ? t("staffKicker", {
                                              station: stationKickerLabel,
                                              count: formattedCount,
                                          })
                                        : t("kicker", { count: formattedCount })}
                                </p>
                                <h1
                                    className={cn(
                                        "break-words font-extrabold",
                                        isIndic
                                            ? "text-[1.08rem] sm:text-[1.25rem] leading-[1.2]"
                                            : "display text-[1.28rem] sm:text-[1.5rem] leading-[1.08]"
                                    )}
                                >
                                    {activeStation
                                        ? t("staffHeadlineMobile", { station: stationDisplay })
                                        : t("headlineMobile")}
                                </h1>
                                <p
                                    className={cn(
                                        "max-w-xl text-muted-foreground",
                                        isIndic
                                            ? "mt-1 text-[10.5px] sm:text-xs leading-[1.35]"
                                            : "mt-1.5 text-[11.5px] sm:text-xs leading-snug"
                                    )}
                                >
                                    {activeStation
                                        ? t("staffLede", { count: formattedCount })
                                        : t("lede", { count: formattedCount })}
                                </p>
                            </div>

                            <HeroPostalCluster
                                variant="mobile"
                                activeScene={activeIdleScene}
                                secondStampCode={secondStampCode}
                                secondStampLabel={secondStampLabel}
                            />
                        </div>

                        <div ref={searchRef ?? localSearchContainerRef} className="mt-2">
                            {search ?? (
                                <SearchBar
                                    id="home-hero"
                                    query={localQuery}
                                    onQueryChange={(val) => setLocalQuery(val)}
                                    searchMode={effectiveMode}
                                    enableSmartHomeSearch
                                    onSubmit={() => navigateToBrowse(localQuery, effectiveMode)}
                                    onClear={() => setLocalQuery("")}
                                    loading={false}
                                    onSuggestionClick={(suggestion) => {
                                        setLocalQuery(suggestion);
                                        navigateToBrowse(suggestion, effectiveMode);
                                    }}
                                    containerRef={localSearchContainerRef}
                                />
                            )}
                        </div>
                    </div>
                </div>

                {/* Mobile Quick tools — 2x2 All-in-one postal utility launchpad + 3 secondary pills */}
                <div className="pt-2.5 pb-4 [contain:layout_style]">
                    <h2
                        className={cn(
                            "font-heading font-extrabold [font-stretch:82%] mb-2",
                            isIndic ? "text-base" : "text-lg"
                        )}
                    >
                        {t("quickTools")}
                    </h2>

                    <div className="grid grid-cols-2 gap-2.5">
                        {/* International — airmail envelope */}
                        <div>
                            <Link
                                href={{ pathname: "/calculator", query: { mode: "intl" } }}
                                onClick={() => triggerHaptic("light")}
                                className="group tap-3d block h-full pb-[4px]"
                            >
                                <span
                                    aria-hidden="true"
                                    className="pointer-events-none absolute inset-x-0 bottom-0 top-[4px] rounded-[18px] bg-[#102E63]"
                                />
                                <span className="tap-3d-face relative z-10 block h-full rounded-[18px] par-avion-stripe p-[4px]">
                                    <span className="flex h-full min-h-[108px] flex-col items-center justify-center gap-1 rounded-[14px] bg-[#1D4E9E] px-2 py-2.5 text-center text-white">
                                        <span className="flex h-10 w-10 items-center justify-center rounded-full bg-white/15">
                                            <Plane
                                                className="h-6 w-6 transition-transform duration-150 ease-out group-active:translate-x-0.5 group-active:-translate-y-0.5 group-active:rotate-6 motion-reduce:transition-none"
                                                strokeWidth={2.2}
                                                aria-hidden="true"
                                            />
                                        </span>
                                        <span
                                            className={cn(
                                                "font-heading font-extrabold leading-tight [font-stretch:85%]",
                                                isIndic ? "text-[14px]" : "text-base"
                                            )}
                                        >
                                            {t("toolIntl")}
                                        </span>
                                        <span
                                            className={cn(
                                                "font-medium leading-tight text-white/85",
                                                isIndic ? "text-[10px]" : "text-[11px]"
                                            )}
                                        >
                                            {t("toolIntlSub")}
                                        </span>
                                    </span>
                                </span>
                            </Link>
                        </div>

                        {/* COD — money green */}
                        <div>
                            <Link
                                href={{ pathname: "/calculator", query: { mode: "cod" } }}
                                onClick={() => triggerHaptic("light")}
                                className="group tap-3d block h-full pb-[4px]"
                            >
                                <span
                                    aria-hidden="true"
                                    className="pointer-events-none absolute inset-x-0 bottom-0 top-[4px] rounded-[18px] bg-[#0D5327]"
                                />
                                <span className="tap-3d-face relative z-10 flex h-full min-h-[108px] flex-col items-center justify-center gap-1 rounded-[18px] bg-[#15803D] px-2 py-2.5 text-center text-white">
                                    <span className="flex h-10 w-10 items-center justify-center rounded-full bg-white/15">
                                        <Banknote
                                            className="h-6 w-6 transition-transform duration-150 ease-out group-active:-rotate-6 group-active:scale-105 motion-reduce:transition-none"
                                            strokeWidth={2.2}
                                            aria-hidden="true"
                                        />
                                    </span>
                                    <span
                                        className={cn(
                                            "font-heading font-extrabold leading-tight [font-stretch:85%]",
                                            isIndic ? "text-[14px]" : "text-base"
                                        )}
                                    >
                                        {t("toolCod")}
                                    </span>
                                    <span
                                        className={cn(
                                            "font-medium leading-tight text-white/85",
                                            isIndic ? "text-[10px]" : "text-[11px]"
                                        )}
                                    >
                                        {t("toolCodSub")}
                                    </span>
                                </span>
                            </Link>
                        </div>

                        {/* Track Parcel — SL Post Red */}
                        <div>
                            <Link
                                href="/track"
                                onClick={() => triggerHaptic("light")}
                                className="group tap-3d block h-full pb-[4px]"
                            >
                                <span
                                    aria-hidden="true"
                                    className="pointer-events-none absolute inset-x-0 bottom-0 top-[4px] rounded-[18px] bg-[#7E0E12]"
                                />
                                <span className="tap-3d-face relative z-10 flex h-full min-h-[108px] flex-col items-center justify-center gap-1 rounded-[18px] bg-primary px-2 py-2.5 text-center text-white">
                                    <span className="flex h-10 w-10 items-center justify-center rounded-full bg-white/15">
                                        <Package
                                            className="h-6 w-6 transition-transform duration-150 ease-out group-active:-translate-y-0.5 group-active:scale-105 motion-reduce:transition-none"
                                            strokeWidth={2.2}
                                            aria-hidden="true"
                                        />
                                    </span>
                                    <span
                                        className={cn(
                                            "font-heading font-extrabold leading-tight [font-stretch:85%]",
                                            isIndic ? "text-[14px]" : "text-base"
                                        )}
                                    >
                                        {t("toolTrack")}
                                    </span>
                                    <span
                                        className={cn(
                                            "font-medium leading-tight text-white/85",
                                            isIndic ? "text-[10px]" : "text-[11px]"
                                        )}
                                    >
                                        {t("toolTrackSub")}
                                    </span>
                                </span>
                            </Link>
                        </div>

                        {/* Local — Pillar-Box Yellow */}
                        <div>
                            <Link
                                href={{ pathname: "/calculator", query: { mode: "local" } }}
                                onClick={() => triggerHaptic("light")}
                                className="group tap-3d block h-full pb-[4px]"
                            >
                                <span
                                    aria-hidden="true"
                                    className="pointer-events-none absolute inset-x-0 bottom-0 top-[4px] rounded-[18px] bg-[#9A6F00]"
                                />
                                <span className="tap-3d-face relative z-10 flex h-full min-h-[108px] flex-col items-center justify-center gap-1 rounded-[18px] bg-secondary px-2 py-2.5 text-center text-secondary-foreground">
                                    <span className="flex h-10 w-10 items-center justify-center rounded-full bg-foreground/10">
                                        <Mail
                                            className="h-6 w-6 transition-transform duration-150 ease-out group-active:-rotate-6 group-active:scale-105 motion-reduce:transition-none"
                                            strokeWidth={2.2}
                                            aria-hidden="true"
                                        />
                                    </span>
                                    <span
                                        className={cn(
                                            "font-heading font-extrabold leading-tight [font-stretch:85%]",
                                            isIndic ? "text-[14px]" : "text-base"
                                        )}
                                    >
                                        {t("toolLocal")}
                                    </span>
                                    <span
                                        className={cn(
                                            "font-medium leading-tight text-secondary-foreground/80",
                                            isIndic ? "text-[10px]" : "text-[11px]"
                                        )}
                                    >
                                        {t("toolLocalSub")}
                                    </span>
                                </span>
                            </Link>
                        </div>
                    </div>

                    {/* Secondary utilities — Directory · Postal News · Post Routes (Beta) */}
                    <div className="mt-2.5 grid grid-cols-2 gap-2.5">
                        <div>
                            <Link
                                href="/browse"
                                onClick={() => triggerHaptic("light")}
                                className={cn(
                                    "tap flex w-full items-center justify-center gap-1.5 rounded-[14px] border border-border bg-card py-2.5 px-3 font-bold shadow-[var(--shadow-elev-1)] hover:bg-secondary/30 transition-all",
                                    isIndic ? "text-xs" : "text-sm"
                                )}
                            >
                                <FolderOpen className="h-4 w-4 shrink-0 text-primary" strokeWidth={2.2} aria-hidden="true" />
                                <span className="truncate">{t("toolDirectory")}</span>
                            </Link>
                        </div>
                        <div>
                            <Link
                                href="/blog"
                                onClick={() => triggerHaptic("light")}
                                className={cn(
                                    "tap flex w-full items-center justify-center gap-1.5 rounded-[14px] border border-border bg-card py-2.5 px-3 font-bold shadow-[var(--shadow-elev-1)] hover:bg-secondary/30 transition-all",
                                    isIndic ? "text-xs" : "text-sm"
                                )}
                            >
                                <Newspaper className="h-4 w-4 shrink-0 text-primary" strokeWidth={2.2} aria-hidden="true" />
                                <span className="truncate">{t("toolGuides")}</span>
                            </Link>
                        </div>
                        <div className="col-span-2">
                            <Link
                                href="/routing"
                                onClick={() => triggerHaptic("light")}
                                className={cn(
                                    "tap flex w-full items-center justify-center gap-1.5 rounded-[14px] border border-border bg-card py-2.5 px-3 font-bold shadow-[var(--shadow-elev-1)] hover:bg-secondary/30 transition-all",
                                    isIndic ? "text-xs" : "text-sm"
                                )}
                            >
                                <Route className="h-4 w-4 shrink-0 text-primary" strokeWidth={2.2} aria-hidden="true" />
                                <span className="truncate">{t("toolRoutes")}</span>
                                <span className="rounded bg-amber-500/20 px-1.5 py-0.5 font-mono text-[9px] font-extrabold uppercase text-amber-900 dark:text-amber-300 shrink-0">
                                    Beta
                                </span>
                            </Link>
                        </div>
                    </div>
                </div>
            </div>

            {/* ==================== DESKTOP COMMAND-DESK HERO ==================== */}
            <div className="hidden md:block container relative z-10 mx-auto px-4 lg:px-6 py-8 lg:py-10">
                <div className="grid grid-cols-12 gap-8 items-start">
                    {/* Left 7 cols: Headline + Smart Omnibox + Live Network Strip */}
                    <div className="col-span-7 flex flex-col justify-between gap-5 min-w-0">
                        <div>
                            <p className="font-mono text-xs font-bold uppercase tracking-wider text-primary mb-2">
                                {activeStation
                                    ? t("staffKicker", {
                                          station: stationKickerLabel,
                                          count: formattedCount,
                                      })
                                    : t("kicker", { count: formattedCount })}
                            </p>
                            <h1
                                className={cn(
                                    "font-extrabold break-words",
                                    isIndic
                                        ? "text-3xl lg:text-4xl leading-[1.16]"
                                        : "display text-4xl lg:text-5xl leading-[0.98]"
                                )}
                            >
                                {activeStation
                                    ? t("staffHeadlineDesktop", { station: stationDisplay })
                                    : t("headlineDesktop", { count: formattedCount })}
                            </h1>
                            <p className="mt-3 max-w-xl text-sm lg:text-base text-muted-foreground leading-relaxed">
                                {activeStation
                                    ? t("staffLede", { count: formattedCount })
                                    : t("lede", { count: formattedCount })}
                            </p>
                        </div>

                        {/* Elevated Desktop Smart Omnibox Card */}
                        <div
                            ref={desktopSearchContainerRef}
                            className="rounded-xl border-2 border-foreground bg-card p-3.5 shadow-[4px_4px_0_0_hsl(var(--foreground))]"
                        >
                            {search ?? (
                                <SearchBar
                                    id="home-hero-desktop"
                                    query={localQuery}
                                    onQueryChange={(val) => setLocalQuery(val)}
                                    searchMode={effectiveMode}
                                    enableSmartHomeSearch
                                    onSubmit={() => navigateToBrowse(localQuery, effectiveMode)}
                                    onClear={() => setLocalQuery("")}
                                    loading={false}
                                    onSuggestionClick={(suggestion) => {
                                        setLocalQuery(suggestion);
                                        navigateToBrowse(suggestion, effectiveMode);
                                    }}
                                    containerRef={desktopSearchContainerRef}
                                    inputRef={desktopSearchInputRef}
                                />
                            )}

                            {/* Quick Example Chips */}
                            {!effectiveQuery && (
                                <div className="mt-2.5 flex flex-wrap items-center gap-1.5 text-xs">
                                    <span className="font-mono text-[10px] font-bold uppercase tracking-wider text-muted-foreground mr-1">
                                        {t("tryLabel")}
                                    </span>
                                    {DESKTOP_QUICK_CHIPS.map((chip) => (
                                        <button
                                            key={chip}
                                            type="button"
                                            onClick={() => {
                                                setLocalQuery(chip);
                                                desktopSearchInputRef.current?.focus();
                                            }}
                                            className="tap rounded border border-border bg-background px-2 py-0.5 font-mono text-[11px] font-medium text-foreground hover:border-foreground transition-colors"
                                        >
                                            {chip}
                                        </button>
                                    ))}
                                </div>
                            )}
                        </div>

                        {/* Live Network Status Strip */}
                        <div className="flex flex-wrap items-center gap-x-4 gap-y-1.5 font-mono text-xs text-muted-foreground pt-0.5">
                            {statusBadgeText && (
                                <span className="inline-flex items-center gap-1.5 font-semibold text-foreground">
                                    <span
                                        className={cn(
                                            "h-2 w-2 rounded-full",
                                            statusInfo?.status === "open"
                                                ? "bg-status-open"
                                                : statusInfo?.status === "holiday"
                                                  ? "bg-status-holiday"
                                                  : statusInfo?.status === "counter-only"
                                                    ? "bg-status-closing"
                                                    : "bg-status-closed"
                                        )}
                                        aria-hidden="true"
                                    />
                                    <span>{statusBadgeText}</span>
                                </span>
                            )}
                            <span>{t("desktopStatsOffices", { count: formattedCount })}</span>
                            <span>{t("desktopStatsDivisions", { count: divisionCount })}</span>
                            {statusInfo?.nextHoliday && (
                                <span>
                                    {t("nextHolidayPrefix")} {statusInfo.nextHoliday.name}
                                </span>
                            )}
                            <span>EN / සිං / த</span>
                        </div>
                    </div>

                    {/* Right 5 cols: Interactive Quick Dispatch Workbench */}
                    <div className="col-span-5 min-w-0">
                        <div className="rounded-xl border-2 border-foreground bg-card shadow-[4px_4px_0_0_hsl(var(--foreground))] overflow-hidden">
                            <div className="par-avion-stripe h-2" aria-hidden="true" />

                            {/* Workbench Header */}
                            <div className="px-4 py-3 border-b border-border flex items-center justify-between gap-2">
                                <div className="min-w-0">
                                    <span className="font-mono text-[10px] font-bold uppercase tracking-wider text-primary block">
                                        {t("workbenchKicker")}
                                    </span>
                                    <h2 className="font-heading text-xl font-extrabold leading-tight [font-stretch:82%]">
                                        {t("workbenchTitle")}
                                    </h2>
                                </div>

                                <div className="flex items-center gap-1.5 shrink-0">
                                    <PillarBox className="w-7 h-auto" />
                                    <Postmark
                                        code={secondStampCode}
                                        label={secondStampLabel}
                                        boxSize={44}
                                        tone="red"
                                        rotate={-10}
                                    />
                                </div>
                            </div>

                            {/* Interactive Tabs */}
                            <div
                                role="tablist"
                                aria-label={t("workbenchTitle")}
                                className="grid grid-cols-3 border-b border-border bg-muted/70 text-xs font-bold"
                            >
                                {(
                                    [
                                        { id: "rates", label: t("workbenchTabRates") },
                                        { id: "track", label: t("workbenchTabTrack") },
                                        { id: "directory", label: t("workbenchTabDirectory") },
                                    ] as const
                                ).map((tab) => {
                                    const active = workbenchTab === tab.id;
                                    return (
                                        <button
                                            key={tab.id}
                                            type="button"
                                            role="tab"
                                            aria-selected={active}
                                            onClick={() => setWorkbenchTab(tab.id)}
                                            className={cn(
                                                "py-2.5 px-2 transition-colors border-b-2 cursor-pointer",
                                                active
                                                    ? "border-foreground bg-card text-foreground"
                                                    : "border-transparent text-muted-foreground hover:text-foreground"
                                            )}
                                        >
                                            {tab.label}
                                        </button>
                                    );
                                })}
                            </div>

                            {/* Tab 1: Postage Rates Compact Launchers */}
                            {workbenchTab === "rates" && (
                                <div className="p-4 space-y-2.5">
                                    <Link
                                        href={{ pathname: "/calculator", query: { mode: "intl" } }}
                                        className="group tap flex items-center gap-3 rounded-lg border-2 border-foreground bg-background p-2.5 hover:-translate-y-0.5 transition-transform"
                                    >
                                        <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-[#1D4E9E] text-white">
                                            <Plane className="h-5 w-5" strokeWidth={2.2} aria-hidden="true" />
                                        </span>
                                        <span className="min-w-0 flex-1">
                                            <span className="flex items-center gap-2">
                                                <span className="font-heading text-sm font-extrabold">
                                                    {t("toolIntl")}
                                                </span>
                                                <span className="rounded bg-[#1D4E9E]/15 px-1.5 py-0.5 font-mono text-[10px] font-bold text-[#1D4E9E] dark:text-sky-300">
                                                    EMS &middot; AIR &middot; SEA
                                                </span>
                                            </span>
                                            <span className="block text-xs text-muted-foreground truncate">
                                                {t("toolIntlSub")}
                                            </span>
                                        </span>
                                        <span className="font-mono text-xs font-bold text-primary shrink-0 inline-flex items-center gap-1">
                                            <span>{t("workbenchCalc")}</span>
                                            <ArrowRight className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5" aria-hidden="true" />
                                        </span>
                                    </Link>

                                    <Link
                                        href={{ pathname: "/calculator", query: { mode: "cod" } }}
                                        className="group tap flex items-center gap-3 rounded-lg border-2 border-foreground bg-background p-2.5 hover:-translate-y-0.5 transition-transform"
                                    >
                                        <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-[#15803D] text-white">
                                            <Banknote className="h-5 w-5" strokeWidth={2.2} aria-hidden="true" />
                                        </span>
                                        <span className="min-w-0 flex-1">
                                            <span className="flex items-center gap-2">
                                                <span className="font-heading text-sm font-extrabold">
                                                    {t("toolCod")}
                                                </span>
                                                <span className="rounded bg-[#15803D]/15 px-1.5 py-0.5 font-mono text-[10px] font-bold text-[#15803D] dark:text-emerald-300">
                                                    DOMESTIC
                                                </span>
                                            </span>
                                            <span className="block text-xs text-muted-foreground truncate">
                                                {t("toolCodSub")}
                                            </span>
                                        </span>
                                        <span className="font-mono text-xs font-bold text-primary shrink-0 inline-flex items-center gap-1">
                                            <span>{t("workbenchCalc")}</span>
                                            <ArrowRight className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5" aria-hidden="true" />
                                        </span>
                                    </Link>

                                    <Link
                                        href={{ pathname: "/calculator", query: { mode: "local" } }}
                                        className="group tap flex items-center gap-3 rounded-lg border-2 border-foreground bg-background p-2.5 hover:-translate-y-0.5 transition-transform"
                                    >
                                        <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-primary text-primary-foreground">
                                            <Mail className="h-5 w-5" strokeWidth={2.2} aria-hidden="true" />
                                        </span>
                                        <span className="min-w-0 flex-1">
                                            <span className="flex items-center gap-2">
                                                <span className="font-heading text-sm font-extrabold">
                                                    {t("toolLocal")}
                                                </span>
                                                <span className="rounded bg-secondary px-1.5 py-0.5 font-mono text-[10px] font-bold text-secondary-foreground">
                                                    SLP
                                                </span>
                                            </span>
                                            <span className="block text-xs text-muted-foreground truncate">
                                                {t("toolLocalSub")}
                                            </span>
                                        </span>
                                        <span className="font-mono text-xs font-bold text-primary shrink-0 inline-flex items-center gap-1">
                                            <span>{t("workbenchCalc")}</span>
                                            <ArrowRight className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5" aria-hidden="true" />
                                        </span>
                                    </Link>

                                    <div className="grid grid-cols-3 gap-2 pt-1">
                                        <Link
                                            href="/browse"
                                            className="tap flex items-center justify-center gap-1 rounded-lg border border-foreground bg-card py-2 px-2 text-xs font-bold hover:bg-muted transition-colors"
                                        >
                                            <FolderOpen className="h-3.5 w-3.5 text-primary shrink-0" aria-hidden="true" />
                                            <span className="truncate">{t("toolDirectory")}</span>
                                        </Link>
                                        <Link
                                            href="/routing"
                                            className="tap flex items-center justify-center gap-1 rounded-lg border border-foreground bg-card py-2 px-2 text-xs font-bold hover:bg-muted transition-colors"
                                        >
                                            <Route className="h-3.5 w-3.5 text-primary shrink-0" aria-hidden="true" />
                                            <span className="truncate">{t("toolRoutes")}</span>
                                        </Link>
                                        <Link
                                            href="/blog"
                                            className="tap flex items-center justify-center gap-1 rounded-lg border border-foreground bg-secondary py-2 px-2 text-xs font-bold text-secondary-foreground hover:opacity-90 transition-opacity"
                                        >
                                            <BookOpen className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                                            <span className="truncate">{t("newsroomCta")}</span>
                                        </Link>
                                    </div>
                                </div>
                            )}

                            {/* Tab 2: Quick Parcel Track */}
                            {workbenchTab === "track" && (
                                <div className="p-4 space-y-3">
                                    <p className="text-xs text-muted-foreground leading-relaxed">
                                        {t("workbenchTrackHint")}
                                    </p>
                                    <form onSubmit={handleQuickTrackSubmit} className="flex gap-2">
                                        <input
                                            type="text"
                                            value={trackInput}
                                            onChange={(e) => setTrackInput(e.target.value)}
                                            placeholder="BD070817564LK / EE..."
                                            aria-label={t("workbenchTabTrack")}
                                            className="min-w-0 flex-1 rounded-lg border-2 border-border bg-background px-3 py-2 font-mono text-xs font-bold text-foreground outline-none focus:border-foreground"
                                        />
                                        <button
                                            type="submit"
                                            className="tap rounded-lg border-2 border-foreground bg-primary px-3.5 py-2 text-xs font-extrabold text-primary-foreground shrink-0 cursor-pointer"
                                        >
                                            {t("workbenchTrackBtn")}
                                        </button>
                                    </form>
                                    {recentParcel ? (
                                        <Link
                                            href={`/track?q=${encodeURIComponent(recentParcel.barcode)}`}
                                            className="tap flex items-center justify-between gap-2 rounded-lg border border-border bg-background p-3 hover:border-foreground transition-colors"
                                        >
                                            <div className="min-w-0">
                                                <span className="font-mono text-xs font-extrabold block truncate">
                                                    {recentParcel.barcode}
                                                </span>
                                                <span className="text-[11px] text-muted-foreground">
                                                    {t("recentTrackedLabel")}
                                                </span>
                                            </div>
                                            <span className="rounded-full bg-secondary px-2 py-0.5 text-[10px] font-extrabold uppercase text-secondary-foreground shrink-0">
                                                {recentParcel.statusLabel}
                                            </span>
                                        </Link>
                                    ) : (
                                        <Link
                                            href="/track"
                                            className="tap flex items-center justify-between rounded-lg border border-border bg-background p-3 text-xs font-semibold text-muted-foreground hover:border-foreground hover:text-foreground transition-colors"
                                        >
                                            <span className="inline-flex items-center gap-2">
                                                <Truck className="h-4 w-4 text-primary" aria-hidden="true" />
                                                <span>{t("workbenchOpenTracker")}</span>
                                            </span>
                                            <ArrowRight className="h-4 w-4" aria-hidden="true" />
                                        </Link>
                                    )}
                                </div>
                            )}

                            {/* Tab 3: Directory A-Z Jump */}
                            {workbenchTab === "directory" && (
                                <div className="p-4 space-y-3">
                                    <p className="text-xs text-muted-foreground">
                                        {t("workbenchDirHint")}
                                    </p>
                                    <div className="grid grid-cols-8 gap-1.5 font-mono text-xs font-bold">
                                        {QUICK_LETTERS.map((letter) => (
                                            <Link
                                                key={letter}
                                                href={`/browse?letter=${letter}`}
                                                className="tap flex items-center justify-center rounded border border-border bg-background py-1.5 hover:border-foreground hover:bg-secondary/35 transition-colors"
                                            >
                                                {letter}
                                            </Link>
                                        ))}
                                    </div>
                                    <Link
                                        href="/browse"
                                        className="tap flex items-center justify-center gap-1.5 rounded-lg border-2 border-foreground bg-background py-2 px-3 text-xs font-bold hover:bg-secondary/30 transition-colors"
                                    >
                                        <span>{t("browseCta")} ({formattedCount})</span>
                                        <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                                    </Link>
                                </div>
                            )}
                        </div>
                    </div>
                </div>
            </div>
        </section>
    );
}
