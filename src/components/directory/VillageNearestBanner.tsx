"use client";

import React, { useState } from "react";
import { Check, Copy, ExternalLink, Info, MapPin, Navigation } from "lucide-react";
import { useLocale, useTranslations } from "next-intl";
import { Link } from "@/navigation";
import { formatDistanceLabel } from "@/lib/geo-nearest";
import { triggerHaptic } from "@/lib/haptics";
import type { PlaceFallbackPayload } from "./types";

interface VillageNearestBannerProps {
    data: PlaceFallbackPayload;
    onSelectAlternatePlace: (slug: string, name: string) => void;
    similarOfficeCount?: number;
    showingSimilarOffices?: boolean;
    onToggleSimilarOffices?: () => void;
}

export default function VillageNearestBanner({
    data,
    onSelectAlternatePlace,
    similarOfficeCount = 0,
    showingSimilarOffices = false,
    onToggleSimilarOffices,
}: VillageNearestBannerProps) {
    const t = useTranslations("PlaceSearch");
    const tActions = useTranslations("Actions");
    const locale = useLocale();
    const [copied, setCopied] = useState(false);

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

    const recommendedDelivery =
        place.nearestOffices.find((o) => o.roles.includes("nearest_delivery") && /^\d{5}$/.test(o.postalCode)) ||
        place.nearestOffices.find((o) => /^\d{5}$/.test(o.postalCode)) ||
        null;

    const handleCopyRecommended = async () => {
        if (!recommendedDelivery?.postalCode) return;
        try {
            await navigator.clipboard.writeText(recommendedDelivery.postalCode);
            triggerHaptic("success");
            setCopied(true);
            setTimeout(() => setCopied(false), 1800);
        } catch {
            // ignore clipboard error
        }
    };

    return (
        <div
            data-testid="village-nearest-banner"
            className="mb-4 rounded-2xl border-2 border-foreground bg-card shadow-[0_3px_0_0_hsl(var(--foreground))] overflow-hidden"
        >
            <div className="h-[3px] w-full airmail-stripe" aria-hidden="true" />
            <div className="p-3.5 sm:p-4 space-y-3">
                {/* Header Row: Location Identity + Shareable Page Link */}
                <div className="flex flex-wrap items-start justify-between gap-2.5">
                    <div className="min-w-0 flex-1">
                        <div className="flex flex-wrap items-center gap-1.5 mb-1">
                            <span className="inline-flex items-center gap-1 rounded-full border border-foreground/70 bg-secondary px-2 py-0.5 font-mono text-[10px] font-extrabold uppercase text-secondary-foreground">
                                <MapPin className="h-3 w-3 shrink-0" aria-hidden="true" />
                                <span>{typeLabel}</span>
                            </span>
                            <span className="font-mono text-[11px] font-semibold text-muted-foreground">
                                {place.dsDivision !== place.name ? `${place.dsDivision} · ` : ""}
                                {place.district} · {place.province}
                            </span>
                            {place.gnCode && (
                                <span className="rounded border border-border bg-muted px-1.5 py-px font-mono text-[10px] font-bold text-muted-foreground">
                                    GN {place.gnCode}
                                </span>
                            )}
                        </div>

                        <h3 className="font-heading text-lg sm:text-xl font-extrabold leading-tight text-foreground break-words">
                            {localizedName}
                            {secondaryScript && (
                                <span className="ml-2 text-sm font-semibold text-muted-foreground">
                                    {secondaryScript}
                                </span>
                            )}
                        </h3>
                        <p className="mt-1 text-xs sm:text-sm font-medium text-muted-foreground">
                            <strong className="text-foreground">
                                {t("noDirectOffice", { place: localizedName })}
                            </strong>{" "}
                            — {t("showingNearest")}
                        </p>
                    </div>

                    <Link
                        href={`/place/${place.slug}`}
                        className="tap inline-flex shrink-0 items-center gap-1 rounded-lg border border-foreground/50 bg-background px-2.5 py-1.5 text-xs font-bold text-foreground hover:bg-secondary/30 transition-colors"
                    >
                        <span>{t("viewPlacePage")}</span>
                        <ExternalLink className="h-3 w-3 shrink-0" aria-hidden="true" />
                    </Link>
                </div>

                {/* Recommended Nearest Delivery Postal Code Callout */}
                {recommendedDelivery && (
                    <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-foreground/30 bg-secondary/20 px-3 py-2">
                        <div className="min-w-0">
                            <span className="block font-mono text-[10px] font-bold uppercase tracking-wider text-muted-foreground">
                                {t("recommendedPostcode")}
                            </span>
                            <div className="mt-0.5 flex flex-wrap items-center gap-1.5 text-xs sm:text-sm font-bold text-foreground">
                                <Link
                                    href={`/office/${recommendedDelivery.slug}`}
                                    className="hover:text-primary underline decoration-foreground/30 underline-offset-2"
                                >
                                    {recommendedDelivery.name}
                                </Link>
                                <span className="text-muted-foreground font-mono text-xs">
                                    · {t("away", { distance: formatDistanceLabel(recommendedDelivery.distanceKm, locale) })}
                                </span>
                            </div>
                        </div>

                        <button
                            type="button"
                            onClick={handleCopyRecommended}
                            className="tap inline-flex h-9 items-center gap-1.5 rounded-md border-2 border-dashed border-foreground bg-card px-3 font-mono text-sm font-black tracking-wider text-foreground hover:bg-secondary/40 transition-colors"
                        >
                            <span>{recommendedDelivery.postalCode}</span>
                            {copied ? (
                                <Check className="h-3.5 w-3.5 text-emerald-600" aria-hidden="true" />
                            ) : (
                                <Copy className="h-3.5 w-3.5 text-muted-foreground" aria-hidden="true" />
                            )}
                            <span className="sr-only">{copied ? tActions("copied") : tActions("copy")}</span>
                        </button>
                    </div>
                )}

                {/* Homonym District Disambiguation Strip */}
                {alternates.length > 0 && (
                    <div className="space-y-1.5 pt-0.5">
                        <span className="block font-mono text-[10px] font-bold uppercase tracking-wider text-muted-foreground">
                            {t("otherLocationsNamed")}:
                        </span>
                        <div className="flex items-center gap-1.5 overflow-x-auto pb-0.5 scrollbar-hide">
                            {alternates.map((alt) => (
                                <button
                                    key={alt.slug}
                                    type="button"
                                    onClick={() => {
                                        triggerHaptic("light");
                                        onSelectAlternatePlace(alt.slug, alt.name);
                                    }}
                                    className="tap shrink-0 inline-flex items-center gap-1.5 rounded-full border-[1.5px] border-foreground/60 bg-background px-2.5 py-1 text-xs font-bold text-foreground hover:border-foreground hover:bg-secondary/35 transition-colors"
                                >
                                    <Navigation className="h-3 w-3 text-primary shrink-0" aria-hidden="true" />
                                    <span>
                                        {alt.name} ({alt.district}
                                        {alt.dsDivision && alt.dsDivision !== alt.name && alt.dsDivision !== alt.district
                                            ? ` · ${alt.dsDivision}`
                                            : ""}
                                        )
                                    </span>
                                    {alt.nearestPostalCode && (
                                        <span className="font-mono text-[10px] text-muted-foreground">
                                            {alt.nearestPostalCode}
                                        </span>
                                    )}
                                </button>
                            ))}
                        </div>
                    </div>
                )}

                {/* Disclaimer + Optional Toggle for Similar-Named Offices */}
                <div className="flex flex-wrap items-center justify-between gap-2 border-t border-dashed border-border pt-2 text-[11px] text-muted-foreground">
                    <p className="flex items-start gap-1.5 leading-snug max-w-2xl">
                        <Info className="h-3.5 w-3.5 shrink-0 mt-0.5 text-muted-foreground" aria-hidden="true" />
                        <span>{t("distanceDisclaimer")}</span>
                    </p>
                    {similarOfficeCount > 0 && onToggleSimilarOffices && (
                        <button
                            type="button"
                            onClick={() => {
                                triggerHaptic("light");
                                onToggleSimilarOffices();
                            }}
                            className="tap shrink-0 font-bold text-primary hover:underline underline-offset-4"
                        >
                            {showingSimilarOffices
                                ? t("backToNearest", { place: localizedName })
                                : t("showSimilarOffices", { count: similarOfficeCount })}
                        </button>
                    )}
                </div>
            </div>
        </div>
    );
}
