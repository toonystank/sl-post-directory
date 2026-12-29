"use client";

import React, { useRef, useEffect, useState } from "react";
import dynamic from "next/dynamic";
import { AlertTriangle, Info, Loader2, LocateFixed, Pin, Plus, Route, SlidersHorizontal, Sparkles, X } from "lucide-react";
import { useLocale, useTranslations } from "next-intl";
import { Link } from "@/navigation";
import { Button } from "@/components/ui/button";
import AddOfficeModal from "@/components/AddOfficeModal";
import { useStaffStation } from "@/context/StaffStationContext";

const BarcodeScannerSheet = dynamic(
    () => import("@/components/tracking/BarcodeScannerSheet"),
    { ssr: false }
);

import { useDirectoryState, type InitialDirectoryData } from "./directory/useDirectoryState";
import { ModeToggle } from "./directory/HomeHero";
import SearchBar from "./directory/SearchBar";
import DirectorySidebar from "./directory/DirectorySidebar";
import MobileFilters from "./directory/MobileFilters";
import DirectoryGrid from "./directory/DirectoryGrid";
import VillageNearestBanner from "./directory/VillageNearestBanner";
import { useServiceLabel } from "./directory/filters";
import { ALPHABET } from "./directory/types";
import { cn } from "@/lib/utils";
import { triggerHaptic } from "@/lib/haptics";

export default function SearchDirectory({
    initialData,
}: {
    initialData?: InitialDirectoryData;
}) {
    const locale = useLocale();
    const t = useTranslations("Search");
    const tBrowse = useTranslations("Browse");
    const tInstall = useTranslations("Install");
    const tStaff = useTranslations("Staff");
    const tPlace = useTranslations("PlaceSearch");
    const { station, hydrated: stationHydrated, mailRoutingEnabled, clearStation } = useStaffStation();
    const serviceLabel = useServiceLabel();

    const {
        query,
        setQuery,
        searchMode,
        setSearchMode,
        activeLetter,
        setActiveLetter,
        activeService,
        setActiveService,
        activeDivision,
        setActiveDivision,
        activeOfficeType,
        setActiveOfficeType,
        only24Hour,
        setOnly24Hour,
        activeDelivery,
        setActiveDelivery,
        activePlaceSlug,
        setActivePlaceSlug,
        availableDivisions,
        availableTypes,
        offices,
        total,
        nextCursor,
        suggestions,
        placeFallback,
        placeNearestOffices,
        showingSimilarOffices,
        setShowingSimilarOffices,
        nearMe,
        triggerNearMe,
        exitNearMe,
        loading,
        initialLoading,
        isOfflineFallback,
        updateUrl,
        fetchOffices,
    } = useDirectoryState(initialData);

    const [filtersOpen, setFiltersOpen] = useState(false);
    const [showStickySearch, setShowStickySearch] = useState(false);
    const [addressScanOpen, setAddressScanOpen] = useState(false);

    const searchContainerRef = useRef<HTMLDivElement>(null);
    const stickySearchContainerRef = useRef<HTMLDivElement>(null);
    const heroInputRef = useRef<HTMLInputElement>(null);
    const resultsSectionRef = useRef<HTMLElement>(null);

    const currentExtra = {
        division: activeDivision,
        officeType: activeOfficeType,
        is24Hour: only24Hour,
        delivery: activeDelivery,
        placeSlug: null as string | null,
    };

    const isShowingVillageNearest = Boolean(
        !nearMe.active && placeFallback && placeNearestOffices.length > 0 && !showingSimilarOffices
    );
    const displayedOffices = nearMe.active
        ? nearMe.offices
        : isShowingVillageNearest
          ? placeNearestOffices
          : offices;
    const displayedTotal = nearMe.active
        ? nearMe.offices.length
        : isShowingVillageNearest
          ? placeNearestOffices.length
          : total;
    const displayedNextCursor = nearMe.active || isShowingVillageNearest ? null : nextCursor;
    const activeOriginCoords = nearMe.active
        ? nearMe.coords
        : isShowingVillageNearest && placeFallback
          ? { lat: placeFallback.place.latitude, lon: placeFallback.place.longitude }
          : null;

    const hasActiveFilters = Boolean(
        query ||
            activePlaceSlug ||
            nearMe.active ||
            activeLetter ||
            activeService ||
            activeDivision ||
            activeOfficeType ||
            only24Hour ||
            activeDelivery
    );
    const activeFilterCount =
        (activeLetter ? 1 : 0) +
        (activeService ? 1 : 0) +
        (activeDivision ? 1 : 0) +
        (activeOfficeType ? 1 : 0) +
        (only24Hour ? 1 : 0) +
        (activeDelivery ? 1 : 0);

    const scrollToResults = () => {
        requestAnimationFrame(() => {
            resultsSectionRef.current?.scrollIntoView({ behavior: "smooth", block: "start" });
        });
    };

    const submitSearch = () => {
        exitNearMe();
        setActivePlaceSlug(null);
        updateUrl(query, searchMode, activeLetter, activeService, currentExtra);
        fetchOffices(query, activeLetter, searchMode, activeService, 0, false, currentExtra);
        scrollToResults();
    };

    const handleClearQuery = () => {
        exitNearMe();
        setQuery("");
        setActivePlaceSlug(null);
        updateUrl("", searchMode, activeLetter, activeService, currentExtra);
        fetchOffices("", activeLetter, searchMode, activeService, 0, false, currentExtra);
    };

    const handleSuggestionClick = (suggestion: string) => {
        exitNearMe();
        setQuery(suggestion);
        setActivePlaceSlug(null);
        updateUrl(suggestion, searchMode, activeLetter, activeService, currentExtra);
        fetchOffices(suggestion, activeLetter, searchMode, activeService, 0, false, currentExtra);
        scrollToResults();
    };

    const handleSelectPlace = (slug: string, name: string) => {
        exitNearMe();
        setQuery(name);
        setActivePlaceSlug(slug);
        updateUrl("", "name", null, null, { placeSlug: slug });
        fetchOffices(name, null, "name", null, 0, false, { placeSlug: slug });
        scrollToResults();
    };

    const handleModeSwitch = (mode: typeof searchMode) => {
        if (mode === searchMode && !hasActiveFilters) return;
        triggerHaptic("light");
        setSearchMode(mode);
        setQuery("");
        setActiveLetter(null);
        setActiveService(null);
        setActiveDivision(null);
        setActiveOfficeType(null);
        setOnly24Hour(false);
        setActiveDelivery(null);
        setFiltersOpen(false);
        updateUrl("", mode, null, null, {});
        fetchOffices("", null, mode, null, 0, false, {});
    };

    const handleLetterFilter = (letter: string) => {
        triggerHaptic("light");
        const newLetter = activeLetter === letter ? null : letter;
        setActiveLetter(newLetter);
        updateUrl(query, searchMode, newLetter, activeService, currentExtra);
        fetchOffices(query, newLetter, searchMode, activeService, 0, false, currentExtra);
    };

    const handleServiceFilter = (service: string) => {
        triggerHaptic("light");
        const newService = activeService === service ? null : service;
        setActiveService(newService);
        updateUrl(query, searchMode, activeLetter, newService, currentExtra);
        fetchOffices(query, activeLetter, searchMode, newService, 0, false, currentExtra);
    };

    const handleDivisionFilter = (division: string | null) => {
        triggerHaptic("light");
        setActiveDivision(division);
        const nextExtra = { ...currentExtra, division };
        updateUrl(query, searchMode, activeLetter, activeService, nextExtra);
        fetchOffices(query, activeLetter, searchMode, activeService, 0, false, nextExtra);
    };

    const handleOfficeTypeFilter = (officeType: string | null) => {
        triggerHaptic("light");
        setActiveOfficeType(officeType);
        const nextExtra = { ...currentExtra, officeType };
        updateUrl(query, searchMode, activeLetter, activeService, nextExtra);
        fetchOffices(query, activeLetter, searchMode, activeService, 0, false, nextExtra);
    };

    const handleToggle24Hour = () => {
        triggerHaptic("light");
        const next = !only24Hour;
        setOnly24Hour(next);
        const nextExtra = { ...currentExtra, is24Hour: next };
        updateUrl(query, searchMode, activeLetter, activeService, nextExtra);
        fetchOffices(query, activeLetter, searchMode, activeService, 0, false, nextExtra);
    };

    const handleDeliveryFilter = (delivery: "yes" | "no" | null) => {
        triggerHaptic("light");
        setActiveDelivery(delivery);
        const nextExtra = { ...currentExtra, delivery };
        updateUrl(query, searchMode, activeLetter, activeService, nextExtra);
        fetchOffices(query, activeLetter, searchMode, activeService, 0, false, nextExtra);
    };

    const handlePopularSearch = (term: string) => {
        triggerHaptic("light");
        setQuery(term);
        setActiveLetter(null);
        setActiveService(null);
        setActiveDivision(null);
        setActiveOfficeType(null);
        setOnly24Hour(false);
        setActiveDelivery(null);
        updateUrl(term, searchMode, null, null, {});
        fetchOffices(term, null, searchMode, null, 0, false, {});
        scrollToResults();
    };

    const clearAll = () => {
        exitNearMe();
        setQuery("");
        setActivePlaceSlug(null);
        setActiveLetter(null);
        setActiveService(null);
        setActiveDivision(null);
        setActiveOfficeType(null);
        setOnly24Hour(false);
        setActiveDelivery(null);
        updateUrl("", searchMode, null, null, {});
        fetchOffices("", null, searchMode, null, 0, false, {});
    };

    const clearSheetFilters = () => {
        setActiveLetter(null);
        setActiveService(null);
        setActiveDivision(null);
        setActiveOfficeType(null);
        setOnly24Hour(false);
        setActiveDelivery(null);
        updateUrl(query, searchMode, null, null, {});
        fetchOffices(query, null, searchMode, null, 0, false, {});
    };

    useEffect(() => {
        const el = searchContainerRef.current;
        if (!el) return;
        const observer = new IntersectionObserver(
            ([entry]) => setShowStickySearch(!entry.isIntersecting),
            { root: null, threshold: 0, rootMargin: "-60px 0px 0px 0px" }
        );
        observer.observe(el);
        return () => observer.disconnect();
    }, []);

    return (
        <section className="relative w-full overflow-x-clip">
            {/* Browse Directory Header */}
            <div className="border-b border-border md:border-b-2 md:border-foreground bg-card/40 md:paper-grain">
                <div className="container mx-auto px-3 sm:px-4 py-2.5 md:py-8">
                    <div className="flex flex-col gap-2 md:flex-row md:items-end md:justify-between">
                        <div className="sr-only md:not-sr-only min-w-0">
                            <h1 className="display text-3xl md:text-5xl break-words">
                                {tBrowse("title")}
                            </h1>
                            <p className="mt-1 text-sm md:text-base text-muted-foreground max-w-2xl">
                                {tBrowse("lede")}
                            </p>
                        </div>
                        {/* Shown only on tablet (md..lg) where sidebar is collapsed */}
                        <ModeToggle
                            searchMode={searchMode}
                            onModeChange={handleModeSwitch}
                            className="hidden md:inline-flex lg:hidden self-start md:self-auto shrink-0"
                        />
                    </div>

                    <div ref={searchContainerRef} className="mt-0 md:mt-4 max-w-3xl">
                        <SearchBar
                            id="browse-hero"
                            inputRef={heroInputRef}
                            query={query}
                            onQueryChange={setQuery}
                            searchMode={searchMode}
                            onSubmit={submitSearch}
                            onClear={handleClearQuery}
                            loading={loading}
                            onSuggestionClick={handleSuggestionClick}
                            onPlaceSelect={handleSelectPlace}
                            onScanAddress={() => {
                                triggerHaptic("light");
                                setAddressScanOpen(true);
                            }}
                            containerRef={searchContainerRef}
                        />
                    </div>

                    {/* Mobile & Tablet (< lg) 1-Tap Quick Filter Rail + A-Z strip */}
                    <div className="mt-2.5 lg:hidden space-y-2">
                        <div className="flex items-center gap-1.5 overflow-x-auto pb-0.5 scrollbar-hide">
                            <button
                                type="button"
                                onClick={() => {
                                    triggerHaptic("light");
                                    setFiltersOpen(true);
                                }}
                                className={cn(
                                    "tap shrink-0 inline-flex h-8 items-center gap-1.5 rounded-full border px-3 text-xs font-bold transition-colors md:border-[1.5px]",
                                    activeFilterCount > 0
                                        ? "border-foreground bg-foreground text-background"
                                        : "border-border bg-card text-foreground md:border-foreground/70"
                                )}
                            >
                                <SlidersHorizontal className="h-3.5 w-3.5" aria-hidden="true" />
                                <span>{t("moreFilters")}</span>
                                {activeFilterCount > 0 && (
                                    <span className="rounded-full bg-primary px-1.5 py-px font-mono text-[10px] text-primary-foreground">
                                        {activeFilterCount}
                                    </span>
                                )}
                            </button>

                            {/* Compact inline Name | Area mode switch on phones */}
                            <div
                                role="radiogroup"
                                aria-label={t("searchBy")}
                                className="md:hidden shrink-0 inline-flex h-8 items-center rounded-full border border-border bg-card p-0.5 text-[11px] font-bold"
                            >
                                {(["name", "division"] as const).map((mode) => {
                                    const active = searchMode === mode;
                                    return (
                                        <button
                                            key={mode}
                                            type="button"
                                            role="radio"
                                            aria-checked={active}
                                            onClick={() => handleModeSwitch(mode)}
                                            className={cn(
                                                "tap rounded-full px-2.5 h-full transition-colors",
                                                active
                                                    ? "bg-foreground text-background"
                                                    : "text-muted-foreground hover:text-foreground"
                                            )}
                                        >
                                            {mode === "name" ? t("modeName") : t("modeArea")}
                                        </button>
                                    );
                                })}
                            </div>

                            <button
                                type="button"
                                onClick={() => {
                                    triggerHaptic("light");
                                    if (nearMe.active) {
                                        exitNearMe();
                                    } else {
                                        void triggerNearMe();
                                    }
                                }}
                                disabled={nearMe.locating}
                                data-testid="mobile-near-me-btn"
                                aria-pressed={nearMe.active}
                                className={cn(
                                    "tap shrink-0 inline-flex h-8 items-center gap-1.5 rounded-full border px-3 text-xs font-extrabold transition-colors md:border-[1.5px]",
                                    nearMe.active
                                        ? "border-foreground bg-primary text-primary-foreground"
                                        : "border-primary/60 bg-secondary/35 text-foreground"
                                )}
                            >
                                {nearMe.locating ? (
                                    <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
                                ) : (
                                    <LocateFixed className="h-3.5 w-3.5 text-primary" aria-hidden="true" />
                                )}
                                <span>{nearMe.locating ? tPlace("nearMeLocating") : tPlace("nearMe")}</span>
                            </button>

                            <button
                                type="button"
                                onClick={() =>
                                    handleDeliveryFilter(activeDelivery === "yes" ? null : "yes")
                                }
                                aria-pressed={activeDelivery === "yes"}
                                className={cn(
                                    "tap shrink-0 h-8 rounded-full border px-3 text-xs font-bold transition-colors md:border-[1.5px]",
                                    activeDelivery === "yes"
                                        ? "border-foreground bg-foreground text-background"
                                        : "border-border bg-card text-foreground md:border-foreground/50"
                                )}
                            >
                                Delivery
                            </button>

                            <button
                                type="button"
                                onClick={() =>
                                    handleDeliveryFilter(activeDelivery === "no" ? null : "no")
                                }
                                aria-pressed={activeDelivery === "no"}
                                className={cn(
                                    "tap shrink-0 h-8 rounded-full border px-3 text-xs font-bold transition-colors md:border-[1.5px]",
                                    activeDelivery === "no"
                                        ? "border-foreground bg-secondary text-secondary-foreground"
                                        : "border-border bg-card text-foreground md:border-foreground/50"
                                )}
                            >
                                Non-Delivery
                            </button>

                            {(["Post Office", "Sub Post Office", "Supra Post Office"] as const).map(
                                (typeOpt) => {
                                    const active = activeOfficeType === typeOpt;
                                    const shortLabel =
                                        typeOpt === "Post Office"
                                            ? "Main PO"
                                            : typeOpt === "Sub Post Office"
                                              ? "Sub PO"
                                              : "Supra";
                                    return (
                                        <button
                                            key={typeOpt}
                                            type="button"
                                            onClick={() =>
                                                handleOfficeTypeFilter(active ? null : typeOpt)
                                            }
                                            aria-pressed={active}
                                            className={cn(
                                                "tap shrink-0 h-8 rounded-full border px-3 text-xs font-bold transition-colors md:border-[1.5px]",
                                                active
                                                    ? "border-foreground bg-foreground text-background"
                                                    : "border-border bg-card text-foreground md:border-foreground/50"
                                            )}
                                        >
                                            {shortLabel}
                                        </button>
                                    );
                                }
                            )}

                            <button
                                type="button"
                                onClick={handleToggle24Hour}
                                aria-pressed={only24Hour}
                                className={cn(
                                    "tap shrink-0 h-8 rounded-full border px-3 text-xs font-bold transition-colors md:border-[1.5px]",
                                    only24Hour
                                        ? "border-foreground bg-primary text-primary-foreground"
                                        : "border-border bg-card text-foreground md:border-foreground/50"
                                )}
                            >
                                24h
                            </button>

                            {mailRoutingEnabled && (
                                <Link
                                    href="/routing"
                                    className="tap shrink-0 inline-flex h-8 items-center gap-1.5 rounded-full border border-primary/50 bg-primary/10 px-3 text-xs font-bold text-primary"
                                >
                                    <Route className="h-3.5 w-3.5" aria-hidden="true" />
                                    <span>Mail Route</span>
                                    <span className="rounded bg-secondary/40 px-1 py-px font-mono text-[9px] font-extrabold uppercase text-foreground">
                                        Beta
                                    </span>
                                </Link>
                            )}
                        </div>

                        <div
                            className="flex items-center gap-1 overflow-x-auto pb-0.5 scrollbar-hide"
                            role="group"
                            aria-label={tBrowse("byLetter")}
                        >
                            <button
                                type="button"
                                onClick={() => {
                                    if (activeLetter) handleLetterFilter(activeLetter);
                                }}
                                aria-pressed={!activeLetter}
                                className={cn(
                                    "tap shrink-0 rounded-md border px-2.5 h-7 font-mono text-[11px] font-bold transition-colors md:border-[1.5px] md:h-8 md:text-xs",
                                    !activeLetter
                                        ? "border-foreground bg-foreground text-background"
                                        : "border-border bg-card text-foreground hover:bg-secondary/40 md:border-foreground"
                                )}
                            >
                                ALL
                            </button>
                            {ALPHABET.map((letter) => {
                                const isSelected = activeLetter === letter;
                                return (
                                    <button
                                        key={letter}
                                        type="button"
                                        onClick={() => handleLetterFilter(letter)}
                                        aria-pressed={isSelected}
                                        className={cn(
                                            "tap shrink-0 flex h-7 min-w-7 px-1.5 items-center justify-center rounded-md border font-mono text-[11px] font-bold transition-colors md:border-[1.5px] md:h-8 md:w-8 md:text-xs",
                                            isSelected
                                                ? "border-primary bg-primary text-primary-foreground"
                                                : "border-border bg-card text-foreground hover:bg-secondary/40 md:border-foreground"
                                        )}
                                    >
                                        {letter}
                                    </button>
                                );
                            })}
                        </div>
                    </div>
                </div>
            </div>

            {showStickySearch && (
                <div
                    ref={stickySearchContainerRef}
                    className="fixed top-[calc(52px+env(safe-area-inset-top))] md:top-16 inset-x-0 z-40 lg:hidden border-b border-border bg-background/95 backdrop-blur-md px-3 py-2"
                >
                    <div className="flex items-center gap-2">
                        <div className="min-w-0 flex-1">
                            <SearchBar
                                id="sticky"
                                isSticky
                                query={query}
                                onQueryChange={setQuery}
                                searchMode={searchMode}
                                onSubmit={submitSearch}
                                onClear={handleClearQuery}
                                loading={loading}
                                onSuggestionClick={handleSuggestionClick}
                                onPlaceSelect={handleSelectPlace}
                                onScanAddress={() => {
                                    triggerHaptic("light");
                                    setAddressScanOpen(true);
                                }}
                                containerRef={stickySearchContainerRef}
                            />
                        </div>
                        <button
                            type="button"
                            onClick={() => {
                                triggerHaptic("light");
                                setFiltersOpen(true);
                            }}
                            aria-label={t("moreFilters")}
                            className={cn(
                                "tap relative inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-md border-2 transition-colors",
                                activeFilterCount > 0
                                    ? "border-foreground bg-foreground text-background"
                                    : "border-foreground bg-card text-foreground"
                            )}
                        >
                            <SlidersHorizontal className="h-4 w-4" aria-hidden="true" />
                            {activeFilterCount > 0 && (
                                <span className="absolute -top-1 -right-1 inline-flex h-4 min-w-4 items-center justify-center rounded-full bg-primary px-1 font-mono text-[9px] font-bold text-primary-foreground">
                                    {activeFilterCount}
                                </span>
                            )}
                        </button>
                    </div>
                </div>
            )}

            <div className="container mx-auto px-3 sm:px-4 py-3.5 md:py-10">
                <div className="flex flex-col lg:flex-row items-start gap-8">
                    <DirectorySidebar
                        searchMode={searchMode}
                        handleModeSwitch={handleModeSwitch}
                        activeLetter={activeLetter}
                        handleLetterFilter={handleLetterFilter}
                        clearLetter={() => handleLetterFilter(activeLetter || "")}
                        activeService={activeService}
                        handleServiceFilter={handleServiceFilter}
                        clearService={() => handleServiceFilter(activeService || "")}
                        activeDivision={activeDivision}
                        availableDivisions={availableDivisions}
                        handleDivisionFilter={handleDivisionFilter}
                        activeOfficeType={activeOfficeType}
                        availableTypes={availableTypes}
                        handleOfficeTypeFilter={handleOfficeTypeFilter}
                        only24Hour={only24Hour}
                        handleToggle24Hour={handleToggle24Hour}
                        activeDelivery={activeDelivery}
                        handleDeliveryFilter={handleDeliveryFilter}
                        handlePopularSearch={handlePopularSearch}
                        nearMeActive={nearMe.active}
                        nearMeLocating={nearMe.locating}
                        onTriggerNearMe={() => void triggerNearMe()}
                        onExitNearMe={exitNearMe}
                    />

                    <section ref={resultsSectionRef} className="flex-1 w-full min-w-0 scroll-mt-28 lg:scroll-mt-8">
                        <div className="mb-3 md:mb-4 flex items-center justify-between gap-2">
                            <div className="min-w-0">
                                <h2 className="font-heading text-lg sm:text-2xl md:text-3xl font-extrabold [font-stretch:82%] truncate">
                                    {nearMe.active
                                        ? tPlace("nearMeTitle")
                                        : isShowingVillageNearest && placeFallback
                                          ? placeFallback.place.name
                                          : activeLetter && query
                                            ? t("resultsForIn", { query, letter: activeLetter })
                                            : activeLetter
                                              ? t("startingWith", { letter: activeLetter })
                                              : query
                                                ? t("resultsFor", { query })
                                                : activeDivision
                                                  ? `${activeDivision} Offices`
                                                  : t("allOffices")}
                                </h2>
                                <p className="mt-0.5 font-mono text-[11px] sm:text-xs text-muted-foreground">
                                    {initialLoading
                                        ? t("searching")
                                        : nearMe.active
                                          ? tPlace("nearMeSubtitle")
                                          : isOfflineFallback
                                            ? tInstall("offlineShowingSaved", { count: displayedTotal.toLocaleString() })
                                            : t("found", { count: displayedTotal.toLocaleString() })}
                                </p>
                            </div>

                            <AddOfficeModal>
                                <Button variant="outline" size="sm" className="h-8 sm:h-10 px-2.5 sm:px-3.5 text-xs sm:text-sm shrink-0 border-border md:border-foreground">
                                    <Plus className="h-3.5 w-3.5 sm:h-4 sm:w-4" />
                                    <span className="sm:hidden">Add</span>
                                    <span className="hidden sm:inline">{t("addOffice")}</span>
                                </Button>
                            </AddOfficeModal>
                        </div>

                        {hasActiveFilters && (
                            <div className="mb-4 flex flex-wrap items-center gap-2">
                                {query && (
                                    <button
                                        type="button"
                                        onClick={handleClearQuery}
                                        className="tap inline-flex items-center gap-1.5 rounded-full border-[1.5px] border-foreground bg-secondary/40 px-3 py-1 text-xs font-semibold hover:bg-secondary/70"
                                    >
                                        <span>&ldquo;{query}&rdquo;</span>
                                        <X className="h-3.5 w-3.5" aria-hidden="true" />
                                    </button>
                                )}
                                {activeDivision && (
                                    <button
                                        type="button"
                                        onClick={() => handleDivisionFilter(null)}
                                        className="tap inline-flex items-center gap-1.5 rounded-full border-[1.5px] border-foreground bg-secondary/40 px-3 py-1 text-xs font-semibold hover:bg-secondary/70"
                                    >
                                        <span>{activeDivision}</span>
                                        <X className="h-3.5 w-3.5" aria-hidden="true" />
                                    </button>
                                )}
                                {activeOfficeType && (
                                    <button
                                        type="button"
                                        onClick={() => handleOfficeTypeFilter(null)}
                                        className="tap inline-flex items-center gap-1.5 rounded-full border-[1.5px] border-foreground bg-secondary/40 px-3 py-1 text-xs font-semibold hover:bg-secondary/70"
                                    >
                                        <span>{activeOfficeType}</span>
                                        <X className="h-3.5 w-3.5" aria-hidden="true" />
                                    </button>
                                )}
                                {only24Hour && (
                                    <button
                                        type="button"
                                        onClick={handleToggle24Hour}
                                        className="tap inline-flex items-center gap-1.5 rounded-full border-[1.5px] border-foreground bg-primary text-primary-foreground px-3 py-1 text-xs font-semibold"
                                    >
                                        <span>24-Hour</span>
                                        <X className="h-3.5 w-3.5" aria-hidden="true" />
                                    </button>
                                )}
                                {activeDelivery && (
                                    <button
                                        type="button"
                                        onClick={() => handleDeliveryFilter(null)}
                                        className="tap inline-flex items-center gap-1.5 rounded-full border-[1.5px] border-foreground bg-secondary/40 px-3 py-1 text-xs font-semibold hover:bg-secondary/70"
                                    >
                                        <span>{activeDelivery === "yes" ? "Delivery Office" : "Non-Delivery"}</span>
                                        <X className="h-3.5 w-3.5" aria-hidden="true" />
                                    </button>
                                )}
                                {activeLetter && (
                                    <button
                                        type="button"
                                        onClick={() => handleLetterFilter(activeLetter)}
                                        className="tap inline-flex items-center gap-1.5 rounded-full border-[1.5px] border-foreground bg-secondary/40 px-3 py-1 font-mono text-xs font-semibold hover:bg-secondary/70"
                                    >
                                        <span>{activeLetter}</span>
                                        <X className="h-3.5 w-3.5" aria-hidden="true" />
                                    </button>
                                )}
                                {activeService && (
                                    <button
                                        type="button"
                                        onClick={() => handleServiceFilter(activeService)}
                                        className="tap inline-flex items-center gap-1.5 rounded-full border-[1.5px] border-foreground bg-secondary/40 px-3 py-1 text-xs font-semibold hover:bg-secondary/70"
                                    >
                                        <span>{serviceLabel(activeService)}</span>
                                        <X className="h-3.5 w-3.5" aria-hidden="true" />
                                    </button>
                                )}
                                <button
                                    type="button"
                                    onClick={clearAll}
                                    className="tap px-2 py-1 text-xs font-semibold text-primary hover:underline underline-offset-4"
                                >
                                    {t("clearAll")}
                                </button>
                            </div>
                        )}

                        {nearMe.errorCode && (
                            <div
                                role="alert"
                                className="mb-4 flex items-center justify-between gap-2 rounded-xl border-2 border-amber-600/60 bg-amber-500/10 px-3.5 py-2.5 text-xs sm:text-sm font-semibold text-foreground"
                            >
                                <div className="flex items-center gap-2 min-w-0">
                                    <AlertTriangle className="h-4 w-4 shrink-0 text-amber-600" aria-hidden="true" />
                                    <span>
                                        {nearMe.errorCode === "denied"
                                            ? tPlace("nearMeDenied")
                                            : nearMe.errorCode === "outside_lk"
                                              ? tPlace("nearMeOutsideLk")
                                              : tPlace("nearMeUnavailable")}
                                    </span>
                                </div>
                                <button
                                    type="button"
                                    onClick={exitNearMe}
                                    aria-label={t("clear")}
                                    className="tap rounded p-1 text-muted-foreground hover:text-foreground"
                                >
                                    <X className="h-4 w-4" aria-hidden="true" />
                                </button>
                            </div>
                        )}

                        {nearMe.active && (
                            <div
                                data-testid="near-me-active-banner"
                                className="mb-4 rounded-xl border-2 border-foreground bg-secondary/20 px-3.5 py-2.5 space-y-1.5"
                            >
                                <div className="flex flex-wrap items-center justify-between gap-2">
                                    <span className="inline-flex items-center gap-1.5 text-xs sm:text-sm font-extrabold text-foreground">
                                        <LocateFixed className="h-4 w-4 text-primary shrink-0" aria-hidden="true" />
                                        <span>{tPlace("nearMeTitle")}</span>
                                    </span>
                                    <button
                                        type="button"
                                        onClick={() => {
                                            triggerHaptic("light");
                                            exitNearMe();
                                        }}
                                        className="tap inline-flex items-center gap-1 rounded-full border border-foreground bg-card px-2.5 py-0.5 text-xs font-bold hover:bg-muted"
                                    >
                                        <span>{tPlace("nearMeClear")}</span>
                                        <X className="h-3 w-3" aria-hidden="true" />
                                    </button>
                                </div>
                                <p className="flex items-start gap-1.5 text-[11px] text-muted-foreground">
                                    <Info className="h-3.5 w-3.5 shrink-0 mt-0.5" aria-hidden="true" />
                                    <span>{tPlace("distanceDisclaimer")}</span>
                                </p>
                            </div>
                        )}

                        {!nearMe.active && placeFallback && placeNearestOffices.length > 0 && (
                            <VillageNearestBanner
                                data={placeFallback}
                                onSelectAlternatePlace={handleSelectPlace}
                                similarOfficeCount={!activePlaceSlug ? offices.length : 0}
                                showingSimilarOffices={showingSimilarOffices}
                                onToggleSimilarOffices={
                                    !activePlaceSlug && offices.length > 0
                                        ? () => setShowingSimilarOffices((v) => !v)
                                        : undefined
                                }
                            />
                        )}

                        {query && !initialLoading && !isShowingVillageNearest && !nearMe.active && suggestions.length > 0 && (
                            <div
                                data-testid="search-did-you-mean"
                                className="mb-3 flex flex-wrap items-center gap-2 rounded-xl border border-foreground/30 bg-secondary/20 px-3 py-2 text-xs sm:text-sm"
                            >
                                <span className="inline-flex items-center gap-1.5 font-semibold text-muted-foreground">
                                    <Sparkles className="h-3.5 w-3.5 shrink-0 text-primary" aria-hidden="true" />
                                    <span>
                                        {suggestions[0].kind === "did_you_mean"
                                            ? t("didYouMean")
                                            : t("alsoMatching")}
                                        :
                                    </span>
                                </span>
                                {suggestions.map((hint) => (
                                    <button
                                        key={`${hint.term}-${hint.postalCode ?? ""}`}
                                        type="button"
                                        onClick={() => {
                                            triggerHaptic("light");
                                            handleSuggestionClick(hint.term);
                                        }}
                                        className="tap inline-flex items-center gap-1.5 rounded-full border-[1.5px] border-foreground bg-card px-2.5 py-0.5 text-xs font-extrabold text-foreground shadow-[0_1px_0_0_hsl(var(--foreground))] hover:bg-secondary/45 transition-colors"
                                    >
                                        <span>{hint.term}</span>
                                        {hint.postalCode && (
                                            <span className="font-mono text-[10.5px] font-bold text-muted-foreground">
                                                {hint.postalCode}
                                            </span>
                                        )}
                                    </button>
                                ))}
                            </div>
                        )}

                        {stationHydrated && station && (
                            <div className="mb-3 flex flex-wrap items-center justify-between gap-2 rounded-xl border border-border md:border-2 md:border-foreground bg-card px-3 py-2 text-xs">
                                <div className="flex items-center gap-2 min-w-0">
                                    <Pin className="h-3.5 w-3.5 shrink-0 text-primary" aria-hidden="true" />
                                    <span className="truncate font-semibold text-foreground">
                                        <span className="font-mono uppercase text-[10px] text-muted-foreground mr-1.5">
                                            {tStaff("myStationShort")}:
                                        </span>
                                        {station.name}
                                        {station.shortCode ? ` [${station.shortCode}]` : ""}
                                        {station.postalCode ? ` · ${station.postalCode}` : ""}
                                    </span>
                                    <span className="hidden sm:inline text-muted-foreground">
                                        · {tStaff("browseBannerHint")}
                                    </span>
                                </div>
                                <div className="flex items-center gap-2 shrink-0">
                                    <button
                                        type="button"
                                        onClick={() => {
                                            triggerHaptic("light");
                                            window.dispatchEvent(new CustomEvent("lpd:open-station-sheet"));
                                        }}
                                        className="font-bold text-primary hover:underline underline-offset-2"
                                    >
                                        {tStaff("changeStation")}
                                    </button>
                                    <button
                                        type="button"
                                        onClick={() => {
                                            triggerHaptic("light");
                                            clearStation();
                                        }}
                                        aria-label={tStaff("clearStation")}
                                        className="tap rounded p-1 text-muted-foreground hover:bg-muted hover:text-foreground"
                                    >
                                        <X className="h-3.5 w-3.5" aria-hidden="true" />
                                    </button>
                                </div>
                            </div>
                        )}

                        <DirectoryGrid
                            offices={displayedOffices}
                            initialLoading={initialLoading}
                            loading={loading}
                            hasActiveFilters={hasActiveFilters}
                            clearAll={clearAll}
                            nextCursor={displayedNextCursor}
                            total={displayedTotal}
                            query={query}
                            activeLetter={activeLetter}
                            searchMode={searchMode}
                            activeService={activeService}
                            extraFilters={currentExtra}
                            originCoords={activeOriginCoords}
                            recommendedPlaceName={
                                isShowingVillageNearest && placeFallback
                                    ? locale === "si" && placeFallback.place.nameSi
                                        ? placeFallback.place.nameSi
                                        : locale === "ta" && placeFallback.place.nameTa
                                          ? placeFallback.place.nameTa
                                          : placeFallback.place.name
                                    : null
                            }
                            fetchOffices={fetchOffices}
                        />

                        {isShowingVillageNearest && placeFallback && (
                            <p className="mt-2 flex items-start gap-1.5 px-1 text-[11px] leading-snug text-muted-foreground">
                                <Info className="h-3.5 w-3.5 shrink-0 mt-0.5" aria-hidden="true" />
                                <span>{tPlace("distanceDisclaimer")}</span>
                            </p>
                        )}
                    </section>
                </div>
            </div>

            <MobileFilters
                open={filtersOpen}
                onOpenChange={setFiltersOpen}
                activeLetter={activeLetter}
                handleLetterFilter={handleLetterFilter}
                activeService={activeService}
                handleServiceFilter={handleServiceFilter}
                activeDivision={activeDivision}
                availableDivisions={availableDivisions}
                handleDivisionFilter={handleDivisionFilter}
                activeOfficeType={activeOfficeType}
                availableTypes={availableTypes}
                handleOfficeTypeFilter={handleOfficeTypeFilter}
                only24Hour={only24Hour}
                handleToggle24Hour={handleToggle24Hour}
                activeDelivery={activeDelivery}
                handleDeliveryFilter={handleDeliveryFilter}
                handlePopularSearch={handlePopularSearch}
                onClear={clearSheetFilters}
                total={total}
            />

            {addressScanOpen && (
                <BarcodeScannerSheet
                    open={addressScanOpen}
                    mode="address"
                    onClose={() => setAddressScanOpen(false)}
                    onApplyBarcodes={() => {}}
                    onApplyPlace={(p) => handleSuggestionClick(p.name)}
                />
            )}
        </section>
    );
}
