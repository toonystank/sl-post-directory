import { cache } from "react";
import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { getTranslations, setRequestLocale } from "next-intl/server";
import { ArrowRight, CheckCircle2, Info, MapPin, Navigation } from "lucide-react";
import { getPlaceBySlug, searchPlaces } from "@/lib/places-db";
import { getLocalOfficeBySlug } from "@/lib/local-sqlite";
import {
    buildGoogleMapsDirectionsUrl,
    formatDistanceLabel,
    resolveEffectivePostalCode,
} from "@/lib/geo-nearest";
import { safeJsonLd } from "@/lib/security";
import {
    buildEnglishCanonicalAlternates,
    buildLocalizedUrl,
    getDefaultOpenGraphImages,
    getOgLocale,
    normalizePostalCode,
    slugifyDivision,
} from "@/lib/site";
import { Link } from "@/navigation";
import { CopyButton } from "@/components/CopyButton";
import { BackButton } from "@/components/BackButton";
import SaveBookmarkButton from "@/components/profile/SaveBookmarkButton";
import PostOfficeCard from "@/components/directory/PostOfficeCard";
import type { PostOffice } from "@/components/directory/types";

export const revalidate = 2592000; // 30-day on-demand ISR cache
export const dynamicParams = true;

// Zero build-time bloat: all 66,500+ village/DS/GN shareable pages render on-demand via ISR.
export function generateStaticParams() {
    return [];
}

const findPlace = cache(async function findPlace(slug: string) {
    return getPlaceBySlug(slug);
});

const findHomonymSiblings = cache(async function findHomonymSiblings(name: string, currentSlug: string, phoneticStrict: string) {
    const res = await searchPlaces(name, { limit: 10 });
    return res.places
        .filter((p) => p.slug !== currentSlug && p.phoneticStrict === phoneticStrict)
        .slice(0, 6);
});

export async function generateMetadata({
    params,
}: {
    params: Promise<{ locale: string; slug: string }>;
}): Promise<Metadata> {
    const { locale, slug } = await params;
    const place = await findPlace(slug);
    if (!place) {
        return { title: "Location Not Found" };
    }

    const eff = resolveEffectivePostalCode(place.nearestOffices ?? []);
    const primaryOffice = eff?.office ?? place.nearestOffices?.[0];
    const effectiveCode = eff?.postalCode || "";

    const codePart = effectiveCode ? ` (${effectiveCode})` : "";
    const title = `${place.name}, ${place.district} — Nearest Post Office & Postal Code${codePart}`;
    const description = primaryOffice
        ? `Find the nearest Sri Lanka Post offices for ${place.name} (${place.dsDivision}, ${place.district} District, ${place.province} Province). Nearest post office: ${primaryOffice.name}${eff?.viaControllingOffice ? ` (under ${eff.viaControllingOffice.name} ${effectiveCode})` : codePart}, ${primaryOffice.distanceKm} km away.`
        : `Find the nearest Sri Lanka Post offices and postal codes for ${place.name} in ${place.district} District, Sri Lanka.`;

    const pathname = `/place/${place.slug}`;
    // Tiered Indexing Strategy:
    // - Index ONLY Tier-1 administrative/town hubs (~339 DS Divisions + major non-PO towns)
    // - Keep smaller villages/hamlets shareable for humans with `noindex, follow` to protect crawl budget
    const isIndexable = Boolean(place.indexable);

    return {
        title,
        description,
        alternates: buildEnglishCanonicalAlternates(pathname),
        robots: isIndexable ? { index: true, follow: true } : { index: false, follow: true },
        openGraph: {
            title: `${title} | Lanka Post`,
            description,
            url: buildLocalizedUrl(pathname, locale),
            locale: getOgLocale(locale),
            images: getDefaultOpenGraphImages(`${place.name} — Nearest Post Office`),
        },
    };
}

export default async function PlaceDetailPage({
    params,
}: {
    params: Promise<{ locale: string; slug: string }>;
}) {
    const { locale, slug } = await params;
    setRequestLocale(locale);

    const place = await findPlace(slug);
    if (!place) {
        notFound();
    }

    const tPlace = await getTranslations("PlaceSearch");
    const tNav = await getTranslations("Nav");
    const siblings = await findHomonymSiblings(place.name, place.slug, place.phoneticStrict);

    const localizedName =
        locale === "si" && place.nameSi
            ? place.nameSi
            : locale === "ta" && place.nameTa
              ? place.nameTa
              : place.name;
    const secondaryNames =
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
    const typeLabel = tPlace(typeKey);

    const nearestList = place.nearestOffices ?? [];
    const effectiveRec = resolveEffectivePostalCode(nearestList);
    const recommendedDelivery = effectiveRec?.office ?? null;
    const recommendedCode = effectiveRec?.postalCode ?? "";
    const recommendedVia = effectiveRec?.viaControllingOffice ?? null;

    // Hydrate full PostOffice cards for crisp display
    const cardOffices: PostOffice[] = nearestList.map((n) => {
        const local = getLocalOfficeBySlug(n.slug);
        if (local) {
            return {
                id: local.id,
                slug: local.slug,
                name: local.name,
                postalCode: normalizePostalCode(local.postalCode),
                latitude: local.latitude ?? n.latitude,
                longitude: local.longitude ?? n.longitude,
                coordPrecision: local.coordPrecision,
                operatingHours: local.operatingHours,
                services: local.services,
                rmsc: local.rmsc,
                fields: local.fields.map((f) => ({ name: f.name, value: f.value })),
                controllingOffice: local.controllingOffice,
                controlledOffices: local.controlledOffices,
                distanceKm: n.distanceKm,
                nearestRoles: n.roles,
            };
        }
        const fields = [{ name: "Type", value: n.type || "Post Office" }];
        if (n.division) fields.push({ name: "Division", value: n.division });
        if (n.delivery) fields.push({ name: "Delivery", value: n.delivery });
        if (n.shortCode) fields.push({ name: "Short Code", value: n.shortCode });
        if (n.phone) fields.push({ name: "Phone", value: n.phone });
        return {
            id: n.officeId,
            slug: n.slug,
            name: n.name,
            postalCode: n.postalCode,
            latitude: n.latitude,
            longitude: n.longitude,
            operatingHours: n.operatingHours ?? null,
            services: [],
            fields,
            rmsc: n.rmsc ?? null,
            distanceKm: n.distanceKm,
            nearestRoles: n.roles,
            controllingOffice: n.controllingOffice
                ? {
                      id: n.controllingOffice.slug,
                      slug: n.controllingOffice.slug,
                      name: n.controllingOffice.name,
                      postalCode: n.controllingOffice.postalCode,
                      shortCode: n.controllingOffice.shortCode,
                  }
                : null,
        };
    });

    const primaryDivisionSlug = slugifyDivision(nearestList[0]?.division || place.district);
    const jsonLd = {
        "@context": "https://schema.org",
        "@type": "Place",
        name: place.name,
        alternateName: [place.nameSi, place.nameTa].filter(Boolean),
        geo: {
            "@type": "GeoCoordinates",
            latitude: place.latitude,
            longitude: place.longitude,
        },
        address: {
            "@type": "PostalAddress",
            addressLocality: place.dsDivision,
            addressRegion: place.district,
            addressCountry: "LK",
            ...(recommendedCode ? { postalCode: recommendedCode } : {}),
        },
    };

    return (
        <div className="min-h-screen bg-background pb-16">
            <script
                type="application/ld+json"
                dangerouslySetInnerHTML={{ __html: safeJsonLd(jsonLd) }}
            />

            {/* Header Hero */}
            <section className="border-b-2 border-foreground bg-card/50 paper-grain">
                <div className="container mx-auto max-w-4xl px-4 py-6 md:py-10">
                    <div className="mb-4 flex items-center justify-between gap-2">
                        <div className="hidden md:block">
                            <BackButton />
                        </div>
                        <nav
                            aria-label="Breadcrumb"
                            className="flex items-center gap-1.5 font-mono text-xs text-muted-foreground overflow-x-auto"
                        >
                            <Link href="/" className="hover:text-foreground">
                                {tNav("home")}
                            </Link>
                            <span>/</span>
                            {primaryDivisionSlug && (
                                <>
                                    <Link
                                        href={`/district/${primaryDivisionSlug}`}
                                        className="hover:text-foreground"
                                    >
                                        {place.district}
                                    </Link>
                                    <span>/</span>
                                </>
                            )}
                            <span className="font-bold text-foreground truncate">{place.name}</span>
                        </nav>
                    </div>

                    <div className="flex flex-wrap items-center justify-between gap-2 mb-2">
                        <div className="flex flex-wrap items-center gap-2">
                            <span className="inline-flex items-center gap-1 rounded-full border-[1.5px] border-foreground bg-secondary px-2.5 py-0.5 font-mono text-[11px] font-extrabold uppercase text-secondary-foreground">
                                <MapPin className="h-3 w-3 shrink-0" aria-hidden="true" />
                                <span>{typeLabel}</span>
                            </span>
                            <span className="font-mono text-xs font-semibold text-muted-foreground">
                                {place.dsDivision !== place.name ? `${place.dsDivision} · ` : ""}
                                {place.district} District · {place.province} Province
                            </span>
                            {place.gnCode && (
                                <span className="rounded border border-border bg-muted px-2 py-0.5 font-mono text-[11px] font-bold text-muted-foreground">
                                    GN {place.gnCode}
                                </span>
                            )}
                        </div>
                        <SaveBookmarkButton
                            targetType="PLACE"
                            targetSlug={place.slug}
                            label={place.name}
                            subtitle={`${place.dsDivision} · ${place.district}`}
                            postalCode={recommendedCode || null}
                            compact
                        />
                    </div>

                    <h1 className="display text-3xl sm:text-4xl md:text-5xl text-foreground break-words">
                        {localizedName}
                    </h1>
                    {secondaryNames && (
                        <p className="mt-1 text-base sm:text-lg font-semibold text-muted-foreground">
                            {secondaryNames}
                        </p>
                    )}

                    <p className="mt-3 text-sm sm:text-base text-muted-foreground max-w-2xl">
                        <strong className="text-foreground">
                            {tPlace("noDirectOffice", { place: localizedName })}
                        </strong>{" "}
                        — {tPlace("showingNearest")}.
                    </p>

                    {/* Recommended Nearest Office & Postal Code Card (unified with #1 Nearest!) */}
                    {recommendedDelivery && recommendedCode && (
                        <div className="mt-5 rounded-2xl border-2 border-foreground bg-card p-4 shadow-[0_3px_0_0_hsl(var(--foreground))] flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                            <div className="min-w-0">
                                <span className="inline-flex items-center gap-1 font-mono text-[10.5px] font-extrabold uppercase tracking-wider text-emerald-700 dark:text-emerald-300">
                                    <CheckCircle2 className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                                    <span>
                                        {recommendedVia
                                            ? `${tPlace("badgeNearest")} · ${tPlace("viaOffice", { office: recommendedVia.name })}`
                                            : tPlace("recommendedPostcode")}
                                    </span>
                                </span>
                                <div className="mt-1 flex flex-wrap items-baseline gap-2">
                                    <Link
                                        href={`/office/${recommendedDelivery.slug}`}
                                        className="font-heading text-xl sm:text-2xl font-extrabold text-foreground hover:text-primary underline decoration-foreground/30 underline-offset-4"
                                    >
                                        {recommendedDelivery.name}
                                    </Link>
                                    <span className="font-mono text-xs font-bold text-muted-foreground">
                                        {tPlace("away", {
                                            distance: formatDistanceLabel(
                                                recommendedDelivery.distanceKm,
                                                locale
                                            ),
                                        })}
                                    </span>
                                </div>
                            </div>

                            <div className="flex flex-wrap items-center gap-2 shrink-0">
                                <div className="inline-flex items-center gap-2 rounded-lg border-2 border-dashed border-foreground bg-secondary/20 px-3.5 py-2">
                                    <span className="font-mono text-xl sm:text-2xl font-black tracking-widest text-foreground">
                                        {recommendedCode}
                                    </span>
                                    <CopyButton text={recommendedCode} />
                                </div>
                                <a
                                    href={buildGoogleMapsDirectionsUrl(
                                        recommendedDelivery.latitude,
                                        recommendedDelivery.longitude,
                                        place.latitude,
                                        place.longitude
                                    )}
                                    target="_blank"
                                    rel="noopener noreferrer"
                                    className="tap inline-flex h-11 items-center gap-1.5 rounded-lg border-2 border-foreground bg-primary px-3.5 text-xs sm:text-sm font-extrabold text-primary-foreground shadow-[0_2px_0_0_hsl(var(--foreground))] hover:opacity-95"
                                >
                                    <Navigation className="h-4 w-4 shrink-0" aria-hidden="true" />
                                    <span>{tPlace("directions")}</span>
                                </a>
                            </div>
                        </div>
                    )}
                </div>
            </section>

            {/* Nearest Post Offices List */}
            <main className="container mx-auto max-w-4xl px-4 pt-6 md:pt-8 space-y-6">
                <div>
                    <h2 className="font-heading text-xl sm:text-2xl font-extrabold [font-stretch:82%] mb-3">
                        {tPlace("showingNearest")} ({cardOffices.length})
                    </h2>
                    <ul className="space-y-3">
                        {cardOffices.map((po, idx) => (
                            <PostOfficeCard
                                key={po.id}
                                office={po}
                                index={idx}
                                originCoords={{ lat: place.latitude, lon: place.longitude }}
                                recommendedPlaceName={localizedName}
                            />
                        ))}
                    </ul>
                </div>

                {/* Distance Disclaimer */}
                <div className="rounded-xl border border-border bg-muted/40 px-4 py-3 text-xs sm:text-sm text-muted-foreground flex items-start gap-2">
                    <Info className="h-4 w-4 shrink-0 mt-0.5" aria-hidden="true" />
                    <p>{tPlace("distanceDisclaimer")}</p>
                </div>

                {/* Homonym Locations in Other Districts */}
                {siblings.length > 0 && (
                    <section className="rounded-2xl border-2 border-foreground/20 bg-card/60 p-4 space-y-2.5">
                        <h3 className="font-heading text-base font-extrabold text-foreground">
                            {tPlace("otherLocationsNamed")}
                        </h3>
                        <div className="flex flex-wrap gap-2">
                            {siblings.map((sib) => (
                                <Link
                                    key={sib.slug}
                                    href={`/place/${sib.slug}`}
                                    className="tap inline-flex items-center gap-1.5 rounded-full border-[1.5px] border-foreground/60 bg-background px-3 py-1.5 text-xs font-bold hover:border-foreground hover:bg-secondary/35 transition-colors"
                                >
                                    <MapPin className="h-3 w-3 text-primary shrink-0" aria-hidden="true" />
                                    <span>
                                        {sib.name} ({sib.district}
                                        {sib.dsDivision && sib.dsDivision !== sib.name
                                            ? ` · ${sib.dsDivision}`
                                            : ""}
                                        )
                                    </span>
                                </Link>
                            ))}
                        </div>
                    </section>
                )}

                {/* Link to District Directory */}
                {primaryDivisionSlug && (
                    <div className="pt-2">
                        <Link
                            href={`/district/${primaryDivisionSlug}`}
                            className="tap inline-flex items-center gap-2 rounded-xl border-2 border-foreground bg-card px-4 py-2.5 text-sm font-extrabold text-foreground shadow-[0_2px_0_0_hsl(var(--foreground))] hover:bg-secondary/30 transition-colors"
                        >
                            <span>{tPlace("browseAllInDistrict", { district: place.district })}</span>
                            <ArrowRight className="h-4 w-4 shrink-0" aria-hidden="true" />
                        </Link>
                    </div>
                )}
            </main>
        </div>
    );
}
