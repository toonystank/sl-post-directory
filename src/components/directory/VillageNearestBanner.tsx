"use client";

import React, { useState } from "react";
import { Check, ExternalLink, MapPin, Navigation, Share2 } from "lucide-react";
import { useLocale, useTranslations } from "next-intl";
import { Link } from "@/navigation";
import { triggerHaptic } from "@/lib/haptics";
import type { PlaceFallbackPayload } from "./types";

interface VillageNearestBannerProps {
    data: PlaceFallbackPayload;
    onSelectAlternatePlace: (slug: string, name: string) => void;
    similarOfficeCount?: number;
    showingSimilarOffices?: boolean;
    onToggleSimilarOffices?: () => void;
}

/**
 * Concept A — Slim Location Context Header for Browse village results.
 * Keeps the header compact and non-repetitive so the #1 Recommended PostOfficeCard
 * immediately below serves as the primary spotlight answer.
 */
export default function VillageNearestBanner({
    data,
    onSelectAlternatePlace,
    similarOfficeCount = 0,
    showingSimilarOffices = false,
    onToggleSimilarOffices,
}: VillageNearestBannerProps) {
    const t = useTranslations("PlaceSearch");
    const locale = useLocale();
    const [shared, setShared] = useState(false);

    const { place, alternates } = data;
    const localizedName =
        locale === "si" && place.nameSi
            ? place.nameSi
            : locale === "ta" && place.nameTa
              ? place.nameTa
              : place.name;
    const secondaryScript =
        locale === "en"
            ? [place.nameSi, place.nameTa].filter(Boolean).join(" · ")
            : place.name !== localizedName
              ? place.name
              : "";

    const typeKey = `type_${place.placeType}` as
        | "type_DS_DIVISION"
        | "type_GN_DIVISION"
        | "type_TOWN"
        | "type_SUBURB"
        | "type_VILLAGE"
        | "type_HAMLET"
        | "type_ESTATE";
    const typeLabel = t(typeKey);

    const handleSharePage = async () => {
        if (typeof window === "undefined") return;
        const prefix = locale === "en" ? "" : `/${locale}`;
        const url = `${window.location.origin}${prefix}/place/${place.slug}`;
        try {
            if (typeof navigator.share === "function") {
                await navigator.share({
                    title: `${localizedName} — Nearest Post Office`,
                    url,
                });
                triggerHaptic("success");
                return;
            }
            await navigator.clipboard.writeText(url);
            triggerHaptic("success");
            setShared(true);
            window.setTimeout(() => setShared(false), 1800);
        } catch {
            // User canceled share sheet or clipboard blocked
        }
    };

    return (
        <div
            data-testid="village-nearest-banner"
            className="mb-3.5 rounded-xl border-[1.5px] border-foreground bg-card overflow-hidden"
        >
            <div className="h-[3px] w-full airmail-stripe" aria-hidden="true" />
            <div className="p-3.5 sm:p-4 space-y-2.5">
                <div className="flex flex-wrap items-start justify-between gap-2.5">
                    <div className="min-w-0 flex-1 space-y-1">
                        <div className="flex flex-wrap items-center gap-1.5">
                            <span className="inline-flex items-center gap-1 rounded-md bg-secondary px-2 py-0.5 font-mono text-[10px] font-extrabold uppercase text-secondary-foreground">
                                <MapPin className="h-3 w-3 shrink-0" aria-hidden="true" />
                                <span>{typeLabel}</span>
                            </span>
                            <span className="font-mono text-[11px] font-semibold text-muted-foreground">
                                {place.dsDivision !== place.name ? `${place.dsDivision} · ` : ""}
                                {place.district} · {place.province}
                            </span>
                            {place.gnCode && (
                                <span className="rounded bg-muted px-1.5 py-px font-mono text-[10px] font-bold text-muted-foreground">
                                    GN {place.gnCode}
                                </span>
                            )}
                        </div>

                        <div className="flex flex-wrap items-baseline gap-x-2.5 gap-y-0.5">
                            <h3 className="font-heading text-xl sm:text-2xl font-black leading-tight text-foreground break-words">
                                {localizedName}
                            </h3>
                            {secondaryScript && (
                                <span className="text-sm font-medium text-muted-foreground">
                                    {secondaryScript}
                                </span>
                            )}
                        </div>

                        <p className="text-xs sm:text-[13px] text-muted-foreground leading-snug">
                            <strong className="text-foreground">
                                {t("noDirectOffice", { place: localizedName })}
                            </strong>{" "}
                            — {t("rankedNearestHint")}.
                        </p>
                    </div>

                    {/* Compact Share + Dedicated Page Action */}
                    <div className="flex items-center gap-1.5 shrink-0">
                        <button
                            type="button"
                            onClick={() => void handleSharePage()}
                            className="tap inline-flex h-8 items-center gap-1.5 rounded-lg border border-border bg-muted/60 px-2.5 text-xs font-bold text-foreground hover:border-foreground hover:bg-secondary/30 transition-colors"
                        >
                            {shared ? (
                                <Check className="h-3.5 w-3.5 text-emerald-600 shrink-0" aria-hidden="true" />
                            ) : (
                                <Share2 className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                            )}
                            <span>{shared ? t("linkCopied") : t("sharePage")}</span>
                        </button>
                        <Link
                            href={`/place/${place.slug}`}
                            aria-label={t("viewPlacePage")}
                            title={t("viewPlacePage")}
                            className="tap inline-flex h-8 w-8 items-center justify-center rounded-lg border border-border bg-background text-muted-foreground hover:border-foreground hover:text-foreground transition-colors"
                        >
                            <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
                        </Link>
                    </div>
                </div>

                {/* Homonym District Disambiguation Strip */}
                {alternates.length > 0 && (
                    <div className="flex flex-wrap items-center gap-1.5 border-t border-dashed border-border pt-2.5">
                        <span className="text-xs font-semibold text-muted-foreground">
                            {t("otherLocationsNamed")}:
                        </span>
                        {alternates.map((alt) => (
                            <button
                                key={alt.slug}
                                type="button"
                                onClick={() => {
                                    triggerHaptic("light");
                                    onSelectAlternatePlace(alt.slug, alt.name);
                                }}
                                className="tap inline-flex items-center gap-1.5 rounded-full border border-border bg-muted/60 px-2.5 py-0.5 text-xs font-bold text-foreground hover:border-foreground hover:bg-secondary/35 transition-colors"
                            >
                                <Navigation className="h-3 w-3 text-primary shrink-0" aria-hidden="true" />
                                <span>
                                    {alt.district}
                                    {alt.dsDivision &&
                                    alt.dsDivision !== alt.name &&
                                    alt.dsDivision !== alt.district
                                        ? ` · ${alt.dsDivision}`
                                        : ""}
                                </span>
                                {alt.nearestPostalCode && (
                                    <span className="font-mono text-[10.5px] text-muted-foreground">
                                        {alt.nearestPostalCode}
                                    </span>
                                )}
                            </button>
                        ))}
                    </div>
                )}

                {/* Optional Toggle for Similar-Named Offices */}
                {similarOfficeCount > 0 && onToggleSimilarOffices && (
                    <div className="border-t border-dashed border-border pt-2 text-xs">
                        <button
                            type="button"
                            onClick={() => {
                                triggerHaptic("light");
                                onToggleSimilarOffices();
                            }}
                            className="tap font-bold text-primary hover:underline underline-offset-4"
                        >
                            {showingSimilarOffices
                                ? t("backToNearest", { place: localizedName })
                                : t("showSimilarOffices", { count: similarOfficeCount })}
                        </button>
                    </div>
                )}
            </div>
        </div>
    );
}
