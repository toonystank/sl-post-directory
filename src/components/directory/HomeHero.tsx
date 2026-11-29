"use client";

import * as React from "react";
import { useLocale, useTranslations } from "next-intl";
import { m } from "motion/react";
import { Link, useRouter } from "@/navigation";
import { BookOpen, FolderOpen, Plane, Banknote, Mail, ChevronRight } from "lucide-react";
import { cn } from "@/lib/utils";
import { HeroBackgroundFlyby, HeroPostalCluster, useHeroIdleScene } from "./HeroPostalScene";
import SearchBar from "./SearchBar";
import { triggerHaptic } from "@/lib/haptics";
import { useStaffStation } from "@/context/StaffStationContext";
import { SearchMode } from "./types";

interface HomeHeroProps {
    /** Optional controlled search bar element */
    search?: React.ReactNode;
    searchMode?: SearchMode;
    onModeChange?: (mode: SearchMode) => void;
    total?: number;
    activeQuery?: string;
    searchRef?: React.Ref<HTMLDivElement>;
}

/** Segmented "Name | Area" control, printed-form style. */
export function ModeToggle({ searchMode, onModeChange, className }: { searchMode: SearchMode; onModeChange: (m: SearchMode) => void; className?: string }) {
    const t = useTranslations("Search");
    const toggleId = React.useId();
    return (
        <div role="radiogroup" aria-label={t("searchBy")} className={cn("inline-flex rounded-md border-[1.5px] border-foreground p-0.5 text-sm font-semibold", className)}>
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
                        <span className="relative z-10">{mode === "name" ? t("modeName") : t("modeArea")}</span>
                    </button>
                );
            })}
        </div>
    );
}

export default function HomeHero({ search, searchMode: controlledMode, total = 4036, activeQuery, searchRef }: HomeHeroProps) {
    const t = useTranslations("Home");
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
    const localSearchContainerRef = React.useRef<HTMLDivElement>(null);
    const heroSectionRef = React.useRef<HTMLElement>(null);
    const activeIdleScene = useHeroIdleScene(heroSectionRef);

    const effectiveMode = controlledMode ?? localMode;
    const effectiveQuery = activeQuery ?? localQuery;

    const navigateToBrowse = (q: string, mode: SearchMode) => {
        const trimmed = q.trim();
        const params = new URLSearchParams();
        if (trimmed) params.set("q", trimmed);
        if (mode !== "name") params.set("mode", mode);
        const qs = params.toString();
        router.push(qs ? `/browse?${qs}` : "/browse");
    };

    return (
        <section
            ref={heroSectionRef}
            className="relative overflow-x-clip border-b border-border/80 md:border-b-2 md:border-foreground md:paper-grain"
        >
            <HeroBackgroundFlyby activeScene={activeIdleScene} />
            <div className="container relative z-10 mx-auto px-4">
                <div className="grid items-start md:items-center gap-3 md:gap-8 md:grid-cols-[minmax(0,1fr)_auto] pt-2 pb-2 md:pt-8 md:pb-6 lg:pt-10 lg:pb-8">
                    {/* Copy + search */}
                    <div className="min-w-0">
                        {/* Mobile & Desktop Top Split: Text at top-left, Signature PillarBox + Postmarks at top-right on mobile */}
                        <div className="flex items-start justify-between gap-2 md:block">
                            <div className="min-w-0 flex-1 pt-0.5">
                                <p
                                    className={cn(
                                        "font-mono font-bold uppercase tracking-wider text-primary mb-1 md:mb-2",
                                        isIndic ? "text-[9.5px] md:text-xs" : "text-[10px] md:text-xs"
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
                                            ? "text-[1.08rem] sm:text-[1.25rem] leading-[1.2] md:text-3xl lg:text-4xl"
                                            : "display text-[1.28rem] sm:text-[1.5rem] leading-[1.08] md:text-4xl lg:text-5xl"
                                    )}
                                >
                                    <span className="md:hidden">
                                        {activeStation
                                            ? t("staffHeadlineMobile", { station: stationDisplay })
                                            : t("headlineMobile")}
                                    </span>
                                    <span className="hidden md:inline">
                                        {activeStation
                                            ? t("staffHeadlineDesktop", { station: stationDisplay })
                                            : t("headlineDesktop")}
                                    </span>
                                </h1>
                                <p
                                    className={cn(
                                        "max-w-xl text-muted-foreground",
                                        isIndic
                                            ? "mt-1 md:mt-2.5 text-[10.5px] sm:text-xs md:text-sm leading-[1.35] md:leading-relaxed"
                                            : "mt-1.5 md:mt-3 text-[11.5px] sm:text-xs md:text-base leading-snug md:leading-relaxed"
                                    )}
                                >
                                    {activeStation
                                        ? t("staffLede", { count: formattedCount })
                                        : t("lede", { count: formattedCount })}
                                </p>
                            </div>

                            {/* Signature Mobile PillarBox + Colombo & Kandy Postmarks top-aligned on right */}
                            <HeroPostalCluster
                                variant="mobile"
                                activeScene={activeIdleScene}
                                secondStampCode={secondStampCode}
                                secondStampLabel={secondStampLabel}
                            />
                        </div>

                        <div ref={searchRef ?? localSearchContainerRef} className="mt-2 md:mt-5 md:max-w-2xl">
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

                        <p className="hidden md:block mt-3 font-mono text-xs text-muted-foreground">
                            {total > 0 && !effectiveQuery
                                ? locale === "si"
                                    ? `තැපැල් කාර්යාල ${formattedCount} · පළාත් 9 · EN / සිං / த`
                                    : locale === "ta"
                                        ? `${formattedCount} அஞ்சல் நிலையங்கள் · 9 மாகாணங்கள் · EN / සිං / த`
                                        : `${formattedCount} offices · 9 provinces · EN / සිං / த`
                                : "EN / සිං / த"}
                        </p>
                    </div>

                    {/* Desktop illustration */}
                    <HeroPostalCluster
                        variant="desktop"
                        activeScene={activeIdleScene}
                        secondStampCode={secondStampCode}
                        secondStampLabel={secondStampLabel}
                    />
                </div>

                {/* Quick tools — calculator first (International + COD + Local, then Directory & Guides) */}
                <div className="pt-2.5 pb-4 md:pt-2 md:pb-10 [contain:layout_style]">
                    <h2
                        className={cn(
                            "font-heading font-extrabold [font-stretch:82%] mb-2 md:mb-3",
                            isIndic ? "text-base md:text-xl" : "text-lg md:text-xl"
                        )}
                    >
                        {t("quickTools")}
                    </h2>

                    <div className="grid grid-cols-2 md:grid-cols-3 gap-2.5 md:gap-4">
                        {/* International — airmail envelope */}
                        <div>
                            <Link
                                href={{ pathname: "/calculator", query: { mode: "intl" } }}
                                onClick={() => triggerHaptic("light")}
                                className="group tap-3d block h-full pb-[4px] md:pb-[3px]"
                            >
                                <span
                                    aria-hidden="true"
                                    className="pointer-events-none absolute inset-x-0 bottom-0 top-[4px] md:top-[3px] rounded-[18px] bg-[#102E63] md:bg-[hsl(var(--shadow-ink))]"
                                />
                                <span className="tap-3d-face relative z-10 block h-full rounded-[18px] par-avion-stripe p-[4px] md:p-[6px] md:border-2 md:border-foreground">
                                    <span className="flex h-full min-h-[108px] md:min-h-[146px] flex-col items-center justify-center gap-1 md:gap-2 rounded-[14px] md:rounded-lg bg-[#1D4E9E] px-2 py-2.5 md:py-4 text-center text-white">
                                        <span className="flex h-10 w-10 md:h-14 md:w-14 items-center justify-center rounded-full bg-white/15">
                                            <Plane
                                                className="h-6 w-6 md:h-9 md:w-9 transition-transform duration-150 ease-out group-hover:translate-x-0.5 group-hover:-translate-y-0.5 group-hover:rotate-6 group-active:translate-x-0.5 group-active:-translate-y-0.5 group-active:rotate-6 motion-reduce:transition-none motion-reduce:transform-none"
                                                strokeWidth={2.2}
                                                aria-hidden="true"
                                            />
                                        </span>
                                        <span
                                            className={cn(
                                                "font-heading font-extrabold leading-tight [font-stretch:85%]",
                                                isIndic ? "text-[14px] md:text-lg" : "text-base md:text-lg"
                                            )}
                                        >
                                            {t("toolIntl")}
                                        </span>
                                        <span
                                            className={cn(
                                                "font-medium leading-tight text-white/85",
                                                isIndic ? "text-[10px] md:text-xs" : "text-[11px] md:text-xs"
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
                                className="group tap-3d block h-full pb-[4px] md:pb-[3px]"
                            >
                                <span
                                    aria-hidden="true"
                                    className="pointer-events-none absolute inset-x-0 bottom-0 top-[4px] md:top-[3px] rounded-[18px] bg-[#0D5327] md:bg-[hsl(var(--shadow-ink))]"
                                />
                                <span className="tap-3d-face relative z-10 flex h-full min-h-[116px] md:min-h-[146px] flex-col items-center justify-center gap-1 md:gap-2 rounded-[18px] bg-[#15803D] px-2 py-2.5 md:py-4 text-center text-white md:border-2 md:border-foreground">
                                    <span className="flex h-10 w-10 md:h-14 md:w-14 items-center justify-center rounded-full bg-white/15">
                                        <Banknote
                                            className="h-6 w-6 md:h-9 md:w-9 transition-transform duration-150 ease-out group-hover:-rotate-6 group-hover:scale-105 group-active:-rotate-6 group-active:scale-105 motion-reduce:transition-none motion-reduce:transform-none"
                                            strokeWidth={2.2}
                                            aria-hidden="true"
                                        />
                                    </span>
                                    <span
                                        className={cn(
                                            "font-heading font-extrabold leading-tight [font-stretch:85%]",
                                            isIndic ? "text-[14px] md:text-lg" : "text-base md:text-lg"
                                        )}
                                    >
                                        {t("toolCod")}
                                    </span>
                                    <span
                                        className={cn(
                                            "font-medium leading-tight text-white/85",
                                            isIndic ? "text-[10px] md:text-xs" : "text-[11px] md:text-xs"
                                        )}
                                    >
                                        {t("toolCodSub")}
                                    </span>
                                </span>
                            </Link>
                        </div>

                        {/* Local — SL Post red, full width on mobile, 3rd card on desktop */}
                        <div className="col-span-2 md:col-span-1">
                            <Link
                                href={{ pathname: "/calculator", query: { mode: "local" } }}
                                onClick={() => triggerHaptic("light")}
                                className="group tap-3d block h-full pb-[4px] md:pb-[3px]"
                            >
                                <span
                                    aria-hidden="true"
                                    className="pointer-events-none absolute inset-x-0 bottom-0 top-[4px] md:top-[3px] rounded-[18px] bg-[#7E0E12] md:bg-[hsl(var(--shadow-ink))]"
                                />
                                <span className="tap-3d-face relative z-10 flex h-full items-center gap-2.5 rounded-[18px] bg-primary px-3 py-2.5 text-white md:min-h-[146px] md:flex-col md:justify-center md:gap-2 md:px-2 md:py-4 md:text-center md:border-2 md:border-foreground">
                                    <span className="flex h-9 w-9 md:h-14 md:w-14 shrink-0 items-center justify-center rounded-full bg-secondary text-secondary-foreground">
                                        <Mail
                                            className="h-5 w-5 md:h-9 md:w-9 transition-transform duration-150 ease-out group-hover:-rotate-6 group-hover:scale-105 group-active:-rotate-6 group-active:scale-105 motion-reduce:transition-none motion-reduce:transform-none"
                                            strokeWidth={2.2}
                                            aria-hidden="true"
                                        />
                                    </span>
                                    <span className="min-w-0 flex-1 md:flex-initial">
                                        <span
                                            className={cn(
                                                "block font-heading font-extrabold leading-tight [font-stretch:85%]",
                                                isIndic ? "text-[14px] md:text-lg" : "text-base md:text-lg"
                                            )}
                                        >
                                            {t("toolLocal")}
                                        </span>
                                        <span
                                            className={cn(
                                                "block font-medium leading-tight opacity-85 truncate md:whitespace-normal",
                                                isIndic ? "text-[10px] md:text-xs" : "text-[11px] md:text-xs"
                                            )}
                                        >
                                            {t("toolLocalSub")}
                                        </span>
                                    </span>
                                    <ChevronRight
                                        className="h-5 w-5 shrink-0 md:hidden transition-transform duration-150 ease-out group-hover:translate-x-1 group-active:translate-x-1 motion-reduce:transition-none motion-reduce:transform-none"
                                        aria-hidden="true"
                                    />
                                </span>
                            </Link>
                        </div>
                    </div>

                    {/* Secondary tools — Directory & Guides side-by-side */}
                    <div className="mt-2.5 md:mt-3 grid grid-cols-2 gap-2.5 md:gap-4">
                        <div>
                            <Link
                                href="/browse"
                                onClick={() => triggerHaptic("light")}
                                className={cn(
                                    "tap flex w-full items-center justify-center gap-1.5 rounded-[14px] border border-border bg-card py-2.5 px-3 font-bold shadow-[var(--shadow-elev-1)] hover:bg-secondary/30 md:rounded-xl md:border-2 md:border-foreground md:shadow-[0_2px_0_0_hsl(var(--foreground))] md:hover:-translate-y-0.5 transition-all",
                                    isIndic ? "text-xs md:text-sm" : "text-sm"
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
                                    "tap flex w-full items-center justify-center gap-1.5 rounded-[14px] border border-border bg-card py-2.5 px-3 font-bold shadow-[var(--shadow-elev-1)] hover:bg-secondary/30 md:rounded-xl md:border-2 md:border-foreground md:shadow-[0_2px_0_0_hsl(var(--foreground))] md:hover:-translate-y-0.5 transition-all",
                                    isIndic ? "text-xs md:text-sm" : "text-sm"
                                )}
                            >
                                <BookOpen className="h-4 w-4 shrink-0 text-primary" strokeWidth={2.2} aria-hidden="true" />
                                <span className="truncate">{t("toolGuides")}</span>
                            </Link>
                        </div>
                    </div>
                </div>
            </div>
        </section>
    );
}

