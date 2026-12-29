"use client";

import React, { useState } from "react";
import { Link } from "@/navigation";
import {
    Building2,
    ChevronRight,
    ChevronDown,
    Copy,
    Check,
    MapPin,
    Navigation,
    Phone,
    Route,
    CheckCircle2,
    XCircle,
} from "lucide-react";
import { m, AnimatePresence } from "motion/react";
import { useLocale, useTranslations } from "next-intl";
import { PostOffice } from "./types";
import { getPostOfficeStatus } from "@/lib/holidays";
import { buildGoogleMapsDirectionsUrl, formatDistanceLabel } from "@/lib/geo-nearest";
import { formatSriLankaPhone, normalizePostalCode } from "@/lib/site";
import { triggerHaptic } from "@/lib/haptics";
import { useStaffStation } from "@/context/StaffStationContext";
import { buildRoutingHref } from "@/lib/staff-station";
import StatusDot from "@/components/brand/StatusDot";
import { cn } from "@/lib/utils";

interface PostOfficeCardProps {
    office: PostOffice;
    index: number;
    originCoords?: { lat: number; lon: number } | null;
    /** When set (Village Nearest mode), elevates card #0 as the primary recommended spotlight */
    recommendedPlaceName?: string | null;
}

/**
 * Mobile-first neo-brutalist office card showing name, short code, copyable postcode,
 * live status, delivery badge, Controlling Office link, RMSC hub, optional proximity
 * distance/role badges, and 1-tap Call/Directions/Route actions.
 */
const PostOfficeCard = React.memo(function PostOfficeCard({
    office,
    index,
    originCoords,
    recommendedPlaceName,
}: PostOfficeCardProps) {
    const [isExpanded, setIsExpanded] = useState(false);
    const [copied, setCopied] = useState(false);
    const locale = useLocale();
    const t = useTranslations("Status");
    const ts = useTranslations("Search");
    const tActions = useTranslations("Actions");
    const tOffice = useTranslations("Office");
    const tStaff = useTranslations("Staff");
    const tPlace = useTranslations("PlaceSearch");
    const { station, hydrated, mailRoutingEnabled } = useStaffStation();
    const isMyStation = hydrated && station?.slug === office.slug;

    const fieldMap = Object.fromEntries(office.fields.map((f) => [f.name, f.value]));
    const type = fieldMap["Type"] || tOffice("typeDefault");
    const grade = fieldMap["Grade"];
    const shortCode = fieldMap["Short Code"];
    const delivery = fieldMap["Delivery"];
    const rawPhone = fieldMap["Phone"] || fieldMap["Telephone"];
    const primaryPhone = rawPhone ? formatSriLankaPhone(rawPhone.split("/")[0].trim()) : "";
    const division = fieldMap["Division"];
    const is24Hour = fieldMap["Is24Hour"] === "true";
    const normalizedCode = normalizePostalCode(office.postalCode);
    const hasCode = Boolean(normalizedCode && !/^(na|n\/a|-|—|none|null)$/i.test(normalizedCode));

    const status = getPostOfficeStatus(
        locale,
        is24Hour,
        office.operatingHours || fieldMap["Working Hours"]
    );
    const statusLabel = status.status === "holiday" ? t("holiday") : t(status.label);

    const subs = office.controlledOffices ?? [];
    const ctrl = office.controllingOffice;
    const ctrlCode = ctrl?.postalCode ? normalizePostalCode(ctrl.postalCode) : "";
    const metaParts = [grade ? `${type} · ${grade}` : type, division].filter(Boolean).join(" · ");
    const isDeliveryYes = /^yes|delivery$/i.test(delivery || "");
    const isDeliveryNo = /^no|non/i.test(delivery || "");

    const handleCopyCode = async (e: React.MouseEvent, overrideCode?: string) => {
        e.preventDefault();
        e.stopPropagation();
        const codeToCopy = overrideCode || normalizedCode;
        if (!codeToCopy) return;
        try {
            await navigator.clipboard.writeText(codeToCopy);
            triggerHaptic("success");
            setCopied(true);
            setTimeout(() => setCopied(false), 1800);
        } catch {
            // fallback ignored
        }
    };

    const hasDistance = typeof office.distanceKm === "number" && Number.isFinite(office.distanceKm);
    const roles = office.nearestRoles ?? [];
    const isRecommendedSpotlight = hasDistance && index === 0 && Boolean(recommendedPlaceName);
    const directionsHref =
        hasDistance && typeof office.latitude === "number" && typeof office.longitude === "number"
            ? buildGoogleMapsDirectionsUrl(
                  office.latitude,
                  office.longitude,
                  originCoords?.lat,
                  originCoords?.lon
              )
            : null;

    return (
        <li
            className={cn(
                "cv-auto rounded-2xl bg-card transition-transform duration-150 hover:-translate-y-0.5 hover:border-primary/80 overflow-hidden md:rounded-xl",
                isRecommendedSpotlight
                    ? "border-2 border-foreground shadow-[0_3px_0_0_hsl(var(--foreground))]"
                    : "border border-border shadow-[var(--shadow-elev-1)] md:border-2 md:border-foreground md:shadow-[0_2px_0_0_hsl(var(--foreground))]"
            )}
        >
            {/* Proximity Role & Distance Header Strip (Unified Stamp Spotlight for #1 Village Match) */}
            {hasDistance && (
                <div
                    className={cn(
                        "flex flex-wrap items-center justify-between gap-1.5 border-b px-3 py-1.5 sm:px-4",
                        isRecommendedSpotlight
                            ? "border-border bg-secondary/25 py-2"
                            : "border-border/80 bg-muted/35"
                    )}
                >
                    <div className="flex flex-wrap items-center gap-1.5">
                        {isRecommendedSpotlight ? (
                            <>
                                <span className="inline-flex items-center rounded bg-primary px-2 py-0.5 font-mono text-[10px] font-extrabold uppercase tracking-wide text-primary-foreground">
                                    {tPlace("recommendedForPlace", { place: recommendedPlaceName! })}
                                </span>
                                {isDeliveryYes && (
                                    <span className="inline-flex items-center rounded bg-emerald-600/15 px-2 py-0.5 text-[10.5px] font-bold text-emerald-800 dark:text-emerald-300">
                                        {tPlace("deliveryBadge")}
                                    </span>
                                )}
                            </>
                        ) : (
                            <>
                                <span className="font-mono text-[11px] font-bold text-muted-foreground">
                                    #{index + 1}
                                </span>
                                {roles.includes("nearest") && (
                                    <span className="inline-flex items-center rounded bg-primary px-2 py-0.5 font-mono text-[10px] font-extrabold uppercase text-primary-foreground">
                                        {tPlace("badgeNearest")}
                                    </span>
                                )}
                                {roles.includes("nearest_delivery") && (
                                    <span className="inline-flex items-center rounded bg-emerald-600/15 px-2 py-0.5 font-mono text-[10px] font-bold text-emerald-800 dark:text-emerald-300">
                                        {tPlace("badgeNearestDelivery")}
                                    </span>
                                )}
                                {roles.includes("nearest_main") && (
                                    <span className="inline-flex items-center rounded bg-secondary/35 px-2 py-0.5 font-mono text-[10px] font-bold text-foreground">
                                        {tPlace("badgeNearestMain")}
                                    </span>
                                )}
                            </>
                        )}
                    </div>
                    <span
                        className={cn(
                            "inline-flex items-center gap-1 font-mono text-[11px] font-extrabold tabular-nums",
                            isRecommendedSpotlight ? "text-primary" : "text-foreground"
                        )}
                    >
                        <MapPin className="h-3 w-3 text-primary shrink-0" aria-hidden="true" />
                        <span>{tPlace("away", { distance: formatDistanceLabel(office.distanceKm!, locale) })}</span>
                    </span>
                </div>
            )}

            {/* Primary Info & Postcode Row */}
            <div className="px-3 pt-2.5 pb-2 sm:px-4 sm:pt-3 sm:pb-2.5">
                <div className="flex items-start justify-between gap-2.5 sm:gap-4">
                    <Link
                        href={`/office/${office.slug}`}
                        className="group min-w-0 flex-1 focus:outline-none"
                    >
                        <div className="flex flex-wrap items-center gap-1.5">
                            <span className="font-heading text-[1rem] sm:text-lg font-extrabold leading-snug text-foreground group-hover:text-primary break-words">
                                {office.name}
                            </span>
                            {shortCode && (
                                <span className="inline-block rounded border border-border bg-muted px-1.5 py-0.5 font-mono text-[10px] font-bold text-foreground">
                                    {shortCode}
                                </span>
                            )}
                            {isMyStation && (
                                <span className="inline-flex items-center rounded-full border border-border bg-muted px-2 py-0.5 text-[10px] font-bold text-foreground">
                                    {tStaff("myStationShort")}
                                </span>
                            )}
                        </div>
                        <div className="mt-1 flex flex-wrap items-center gap-x-1.5 gap-y-1 text-xs sm:text-[0.82rem] font-medium text-muted-foreground">
                            {metaParts && <span>{metaParts}</span>}
                            {metaParts && <span aria-hidden="true">·</span>}
                            <StatusDot status={status.status} label={statusLabel} className="text-xs sm:text-[0.82rem]" />
                            {isDeliveryYes && (
                                <span className="inline-flex items-center gap-1 rounded-full border border-border bg-muted/60 px-2 py-0.5 text-[10px] font-bold text-foreground">
                                    <CheckCircle2 className="h-3 w-3 text-muted-foreground" aria-hidden="true" />
                                    {tOffice("deliveryShort")}
                                </span>
                            )}
                            {isDeliveryNo && (
                                <span className="inline-flex items-center gap-1 rounded-full border border-secondary/45 bg-secondary/15 px-2 py-0.5 text-[10px] font-bold text-foreground">
                                    <XCircle className="h-3 w-3 text-muted-foreground" aria-hidden="true" />
                                    {tOffice("nonDeliveryShort")}
                                </span>
                            )}
                        </div>
                    </Link>

                    {/* Copyable Postcode Badge (elevated gold stamp on #1 Village Spotlight; clean `via` fallback for uncoded SPOs) */}
                    {hasCode ? (
                        <div className="shrink-0 flex flex-col items-end gap-0.5">
                            {isRecommendedSpotlight && (
                                <span className="font-mono text-[9.5px] font-bold uppercase tracking-wider text-muted-foreground">
                                    {tPlace("usePostcode")}
                                </span>
                            )}
                            <button
                                type="button"
                                onClick={handleCopyCode}
                                aria-label={`${tActions("copy")} ${normalizedCode}`}
                                title={copied ? tActions("copied") : `${tActions("copy")}: ${normalizedCode}`}
                                className={cn(
                                    "tap inline-flex h-8 sm:h-10 items-center gap-1.5 rounded-md px-2 sm:px-2.5 font-mono text-xs sm:text-sm font-black tracking-wide transition-colors",
                                    isRecommendedSpotlight
                                        ? copied
                                            ? "border-2 border-emerald-700 bg-emerald-600/15 text-emerald-900 dark:text-emerald-200"
                                            : "border-2 border-foreground bg-secondary text-secondary-foreground shadow-[0_2px_0_0_hsl(var(--foreground))] hover:opacity-95"
                                        : copied
                                          ? "border-[1.5px] border-dashed border-secondary bg-secondary/20 text-foreground"
                                          : "border-[1.5px] border-dashed border-foreground/60 bg-background/70 text-foreground hover:bg-secondary/35"
                                )}
                            >
                                <span>{normalizedCode}</span>
                                {copied ? (
                                    <Check className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                                ) : (
                                    <Copy
                                        className={cn(
                                            "h-3.5 w-3.5 shrink-0",
                                            isRecommendedSpotlight ? "text-secondary-foreground/80" : "text-muted-foreground"
                                        )}
                                        aria-hidden="true"
                                    />
                                )}
                            </button>
                        </div>
                    ) : hasDistance && ctrlCode ? (
                        <div className="shrink-0 flex flex-col items-end gap-0.5">
                            {isRecommendedSpotlight ? (
                                <>
                                    <span className="font-mono text-[9.5px] font-bold uppercase tracking-wider text-muted-foreground">
                                        {ctrl?.name
                                            ? tPlace("viaOffice", { office: ctrl.name })
                                            : tPlace("usePostcode")}
                                    </span>
                                    <button
                                        type="button"
                                        onClick={(e) => void handleCopyCode(e, ctrlCode)}
                                        aria-label={`${tActions("copy")} ${ctrlCode}`}
                                        title={copied ? tActions("copied") : `${tActions("copy")}: ${ctrlCode}`}
                                        className={cn(
                                            "tap inline-flex h-8 sm:h-10 items-center gap-1.5 rounded-md px-2 sm:px-2.5 font-mono text-xs sm:text-sm font-black tracking-wide transition-colors",
                                            copied
                                                ? "border-2 border-emerald-700 bg-emerald-600/15 text-emerald-900 dark:text-emerald-200"
                                                : "border-2 border-foreground bg-secondary text-secondary-foreground shadow-[0_2px_0_0_hsl(var(--foreground))] hover:opacity-95"
                                        )}
                                    >
                                        <span>{ctrlCode}</span>
                                        {copied ? (
                                            <Check className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                                        ) : (
                                            <Copy className="h-3.5 w-3.5 shrink-0 text-secondary-foreground/80" aria-hidden="true" />
                                        )}
                                    </button>
                                </>
                            ) : (
                                <span className="inline-flex h-8 items-center rounded-md border border-border bg-muted/60 px-2 font-mono text-[11px] font-bold text-muted-foreground">
                                    {tPlace("viaCode", { code: ctrlCode })}
                                </span>
                            )}
                        </div>
                    ) : null}
                </div>

                {/* Controlling Office & RMSC Routing Strip (stacks cleanly on mobile so long TPO hubs never squeeze Controlling Office) */}
                {(ctrl || office.rmsc) && (
                    <div className="mt-2 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-1 sm:gap-2 rounded-lg bg-muted/45 px-2.5 py-1.5 text-[11px] sm:text-xs">
                        {ctrl ? (
                            <Link
                                href={`/office/${ctrl.slug}`}
                                className="tap inline-flex items-center gap-1.5 min-w-0 max-w-full font-semibold text-foreground hover:text-primary"
                            >
                                <Building2 className="h-3.5 w-3.5 shrink-0 text-primary" aria-hidden="true" />
                                <span className="text-muted-foreground shrink-0">{tOffice("controlledBy")}:</span>
                                <span className="truncate underline decoration-foreground/30 underline-offset-2">
                                    {ctrl.name}
                                </span>
                                {ctrl.shortCode && (
                                    <span className="rounded bg-card px-1 py-px font-mono text-[10px] font-bold border border-border shrink-0">
                                        {ctrl.shortCode}
                                    </span>
                                )}
                                {ctrlCode && (
                                    <span className="font-mono text-[11px] text-muted-foreground shrink-0">
                                        {ctrlCode}
                                    </span>
                                )}
                            </Link>
                        ) : (
                            <span className="font-mono text-[11px] text-muted-foreground truncate">
                                {tOffice("rmsc")}: <strong className="text-foreground">{office.rmsc}</strong>
                            </span>
                        )}

                        {ctrl && office.rmsc && (
                            <span className="font-mono text-[10px] font-semibold text-muted-foreground truncate sm:shrink-0">
                                {tOffice("rmsc")}: {office.rmsc}
                            </span>
                        )}
                    </div>
                )}

                {/* Expandable Sub-Offices Drawer */}
                {subs.length > 0 && (
                    <div className="mt-2 border-t border-dashed border-border pt-2">
                        <button
                            type="button"
                            onClick={() => setIsExpanded((v) => !v)}
                            aria-expanded={isExpanded}
                            className="tap -ml-1 inline-flex items-center gap-1 rounded px-1 py-0.5 text-xs font-semibold text-muted-foreground hover:text-primary"
                        >
                            <ChevronDown className={cn("h-3.5 w-3.5 transition-transform duration-150", isExpanded && "rotate-180")} />
                            {ts("subOffices", { count: subs.length })}
                        </button>
                        <AnimatePresence initial={false}>
                            {isExpanded && (
                                <m.ul
                                    initial={{ opacity: 0, y: -4 }}
                                    animate={{ opacity: 1, y: 0 }}
                                    exit={{ opacity: 0, y: -4 }}
                                    transition={{ duration: 0.16, ease: [0.16, 1, 0.3, 1] }}
                                    className="ml-1 mt-1.5 space-y-1 border-l-2 border-secondary pl-3"
                                >
                                    {subs.map((sub) => (
                                        <li key={sub.id}>
                                            <Link
                                                href={`/office/${sub.slug}`}
                                                className="tap flex items-center justify-between gap-2 py-1.5 text-sm hover:text-primary"
                                            >
                                                <span className="flex items-center gap-1.5 min-w-0">
                                                    <span className="truncate font-medium">{sub.name}</span>
                                                    {sub.shortCode && (
                                                        <span className="rounded border border-border bg-muted px-1 py-px font-mono text-[10px] font-bold shrink-0">
                                                            {sub.shortCode}
                                                        </span>
                                                    )}
                                                </span>
                                                <span className="font-mono text-xs font-bold text-muted-foreground shrink-0">
                                                    {normalizePostalCode(sub.postalCode) || "—"}
                                                </span>
                                            </Link>
                                        </li>
                                    ))}
                                </m.ul>
                            )}
                        </AnimatePresence>
                    </div>
                )}
            </div>

            {/* Mobile-first Quick Action Bar */}
            <div className="grid grid-cols-[repeat(auto-fit,minmax(0,1fr))] divide-x divide-border border-t border-border bg-muted/20 text-xs font-semibold">
                {primaryPhone && (
                    <a
                        href={`tel:${primaryPhone.replace(/[^0-9+]/g, "")}`}
                        aria-label={`${tActions("call")} ${office.name} (${primaryPhone})`}
                        className="tap flex h-9 sm:h-10 items-center justify-center gap-1.5 px-2 text-foreground hover:bg-secondary/35 transition-colors"
                    >
                        <Phone className="h-3.5 w-3.5 shrink-0 text-primary" strokeWidth={2.2} aria-hidden="true" />
                        <span className="truncate">{primaryPhone}</span>
                    </a>
                )}

                {directionsHref && (
                    <a
                        href={directionsHref}
                        target="_blank"
                        rel="noopener noreferrer"
                        aria-label={`${tPlace("directions")} ${office.name}`}
                        className={cn(
                            "tap flex h-9 sm:h-10 items-center justify-center gap-1.5 px-2 transition-colors",
                            isRecommendedSpotlight
                                ? "bg-primary text-primary-foreground font-extrabold hover:opacity-95"
                                : "text-foreground hover:bg-secondary/35"
                        )}
                    >
                        <Navigation
                            className={cn(
                                "h-3.5 w-3.5 shrink-0",
                                isRecommendedSpotlight ? "text-primary-foreground" : "text-primary"
                            )}
                            strokeWidth={2.2}
                            aria-hidden="true"
                        />
                        <span className="truncate">{tPlace("directions")}</span>
                    </a>
                )}

                {mailRoutingEnabled && (
                    <Link
                        href={buildRoutingHref(office.slug, hydrated ? station : null)}
                        className="tap flex h-9 sm:h-10 items-center justify-center gap-1.5 px-2 text-foreground hover:bg-secondary/35 transition-colors"
                    >
                        <Route className="h-3.5 w-3.5 shrink-0 text-primary" aria-hidden="true" />
                        <span>{tOffice("routeAction")}</span>
                    </Link>
                )}

                <Link
                    href={`/office/${office.slug}`}
                    className="tap flex h-9 sm:h-10 items-center justify-center gap-1 px-2 text-foreground hover:bg-secondary/35 transition-colors"
                >
                    <span>{tOffice("detailsAction")}</span>
                    <ChevronRight className="h-4 w-4 shrink-0 text-muted-foreground" aria-hidden="true" />
                </Link>
            </div>
        </li>
    );
});

export default PostOfficeCard;
