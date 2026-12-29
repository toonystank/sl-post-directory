import { useState, useCallback, useRef, useEffect } from "react";
import { useSearchParams } from "next/navigation";
import { useRouter } from "@/navigation";
import { saveOfficesToOfflineCache, searchOfflineOfficesCache } from "@/lib/pwa";
import {
    ensureLocalOfficeIndex,
    getLoadedOfficeIndexSync,
} from "@/lib/office-index-client";
import { isValidSriLankaCoord, type NearestOfficeResult } from "@/lib/geo-nearest";
import type {
    PlaceFallbackPayload,
    PlaceSummary,
    PostOffice,
    SearchMode,
    SearchResponse,
    SearchSuggestionHint,
} from "./types";

const PAGE_LIMIT = 24;

export interface DirectoryExtraFilters {
    division?: string | null;
    officeType?: string | null;
    is24Hour?: boolean;
    delivery?: "yes" | "no" | null;
    placeSlug?: string | null;
}

export interface InitialDirectoryData {
    offices: PostOffice[];
    total: number;
    nextCursor: number | null;
    divisions: string[];
}

export interface NearMeState {
    active: boolean;
    locating: boolean;
    coords: { lat: number; lon: number } | null;
    errorCode: "denied" | "unavailable" | "outside_lk" | null;
    offices: PostOffice[];
}

function nearestResultToPostOffice(n: NearestOfficeResult): PostOffice {
    const syncEngine = getLoadedOfficeIndexSync();
    const hydrated = syncEngine?.getBySlug(n.slug);
    if (hydrated) {
        return {
            ...hydrated,
            latitude: hydrated.latitude ?? n.latitude,
            longitude: hydrated.longitude ?? n.longitude,
            distanceKm: n.distanceKm,
            nearestRoles: n.roles,
        };
    }

    const fields: { name: string; value: string }[] = [{ name: "Type", value: n.type || "Post Office" }];
    if (n.division) fields.push({ name: "Division", value: n.division });
    if (n.delivery) fields.push({ name: "Delivery", value: n.delivery });
    if (n.shortCode) fields.push({ name: "Short Code", value: n.shortCode });
    if (n.phone) fields.push({ name: "Phone", value: n.phone });
    if (n.operatingHours) fields.push({ name: "Working Hours", value: n.operatingHours });

    return {
        id: n.officeId,
        slug: n.slug,
        name: n.name,
        postalCode: n.postalCode,
        latitude: n.latitude,
        longitude: n.longitude,
        coordPrecision: n.coordPrecision ?? null,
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
}

function shouldTriggerVillageFallback(
    query: string,
    mode: SearchMode,
    cursor: number,
    res: SearchResponse
): boolean {
    const trimmed = query.trim();
    if (!trimmed || trimmed.length < 2 || mode !== "name" || cursor !== 0) return false;
    if (/^\d+$/.test(trimmed)) return false;
    if (res.offices.length === 0) return true;
    if (res.topMatchKind === "fuzzy") return true;
    if (typeof res.topMatchScore === "number" && res.topMatchScore < 650) return true;
    return false;
}

export function useDirectoryState(initialData?: InitialDirectoryData) {
    const router = useRouter();
    const searchParams = useSearchParams();

    const urlQuery = searchParams.get("q") || "";
    const urlMode = (searchParams.get("mode") as SearchMode) || "name";
    const urlLetter = searchParams.get("letter") || null;
    const urlService = searchParams.get("service") || null;
    const urlDivision = searchParams.get("division") || null;
    const urlOfficeType = searchParams.get("type") || null;
    const urlIs24Hour = searchParams.get("is24Hour") === "1" || searchParams.get("is24Hour") === "true";
    const rawUrlDelivery = searchParams.get("delivery");
    const urlDelivery: "yes" | "no" | null =
        rawUrlDelivery === "yes" || rawUrlDelivery === "no" ? rawUrlDelivery : null;
    const urlPlaceSlug = searchParams.get("place") || null;
    const urlNearMe = searchParams.get("nearMe") === "1";

    const hasUrlFilters = Boolean(
        urlQuery ||
            urlLetter ||
            urlService ||
            urlDivision ||
            urlOfficeType ||
            urlIs24Hour ||
            urlDelivery ||
            urlPlaceSlug ||
            urlNearMe
    );

    const syncEngineAtInit = getLoadedOfficeIndexSync();
    const syncInitialResult =
        syncEngineAtInit && !urlPlaceSlug && !urlNearMe
            ? syncEngineAtInit.query({
                  q: urlQuery,
                  mode: urlMode,
                  letter: urlLetter,
                  service: urlService,
                  division: urlDivision,
                  officeType: urlOfficeType,
                  is24Hour: urlIs24Hour,
                  delivery: urlDelivery,
                  cursor: 0,
                  limit: PAGE_LIMIT,
              })
            : !hasUrlFilters && initialData && initialData.offices.length > 0
              ? initialData
              : null;

    const [query, setQuery] = useState(urlQuery);
    const [searchMode, setSearchMode] = useState<SearchMode>(urlMode);
    const [activeLetter, setActiveLetter] = useState<string | null>(urlLetter);
    const [activeService, setActiveService] = useState<string | null>(urlService);
    const [activeDivision, setActiveDivision] = useState<string | null>(urlDivision);
    const [activeOfficeType, setActiveOfficeType] = useState<string | null>(urlOfficeType);
    const [only24Hour, setOnly24Hour] = useState<boolean>(urlIs24Hour);
    const [activeDelivery, setActiveDelivery] = useState<"yes" | "no" | null>(urlDelivery);
    const [activePlaceSlug, setActivePlaceSlug] = useState<string | null>(urlPlaceSlug);

    const [availableDivisions, setAvailableDivisions] = useState<string[]>(
        () => syncEngineAtInit?.divisions ?? initialData?.divisions ?? []
    );
    const [availableTypes, setAvailableTypes] = useState<string[]>(
        () => syncEngineAtInit?.types ?? ["Post Office", "Sub Post Office"]
    );

    const [offices, setOffices] = useState<PostOffice[]>(() => syncInitialResult?.offices ?? []);
    const [total, setTotal] = useState<number>(() => syncInitialResult?.total ?? 0);
    const [nextCursor, setNextCursor] = useState<number | null>(() => syncInitialResult?.nextCursor ?? null);
    const [suggestions, setSuggestions] = useState<SearchSuggestionHint[]>(
        () => (syncInitialResult && "suggestions" in syncInitialResult ? syncInitialResult.suggestions ?? [] : [])
    );
    const [placeFallback, setPlaceFallback] = useState<PlaceFallbackPayload | null>(null);
    const [placeNearestOffices, setPlaceNearestOffices] = useState<PostOffice[]>([]);
    const [showingSimilarOffices, setShowingSimilarOffices] = useState(false);

    const [nearMe, setNearMe] = useState<NearMeState>({
        active: false,
        locating: false,
        coords: null,
        errorCode: null,
        offices: [],
    });

    const [loading, setLoading] = useState(false);
    const [initialLoading, setInitialLoading] = useState<boolean>(() => syncInitialResult === null);
    const [isOfflineFallback, setIsOfflineFallback] = useState(false);

    const isRestoringRef = useRef(false);
    const activeAbortRef = useRef<AbortController | null>(null);
    const placeAbortRef = useRef<AbortController | null>(null);
    const nearMeAutoTriggeredRef = useRef(false);
    const lastFetchedRef = useRef<{
        q: string;
        mode: SearchMode;
        letter: string | null;
        service: string | null;
        division: string | null;
        officeType: string | null;
        is24Hour: boolean;
        delivery: "yes" | "no" | null;
        placeSlug: string | null;
    } | null>(
        syncInitialResult
            ? {
                  q: urlQuery,
                  mode: urlMode,
                  letter: urlLetter,
                  service: urlService,
                  division: urlDivision,
                  officeType: urlOfficeType,
                  is24Hour: urlIs24Hour,
                  delivery: urlDelivery,
                  placeSlug: null,
              }
            : null
    );

    const updateUrl = useCallback(
        (
            q: string,
            mode: SearchMode,
            letter: string | null,
            service: string | null,
            extra: DirectoryExtraFilters = {}
        ) => {
            const params = new URLSearchParams();
            if (extra.placeSlug) {
                params.set("place", extra.placeSlug);
            } else {
                if (q) params.set("q", q);
                if (mode !== "name") params.set("mode", mode);
                if (letter) params.set("letter", letter);
                if (service) params.set("service", service);
                if (extra.division) params.set("division", extra.division);
                if (extra.officeType) params.set("type", extra.officeType);
                if (extra.is24Hour) params.set("is24Hour", "1");
                if (extra.delivery) params.set("delivery", extra.delivery);
            }
            const paramString = params.toString();
            const newUrl = paramString ? `/browse?${paramString}` : "/browse";
            router.replace(newUrl, { scroll: false });
        },
        [router]
    );

    const applyPlacePayload = useCallback((payload: PlaceFallbackPayload | null) => {
        setPlaceFallback(payload);
        setShowingSimilarOffices(false);
        if (payload && payload.place.nearestOffices.length > 0) {
            setPlaceNearestOffices(payload.place.nearestOffices.map(nearestResultToPostOffice));
        } else {
            setPlaceNearestOffices([]);
        }
    }, []);

    const lookupVillageFallbackAsync = useCallback(
        async (searchQuery: string, division?: string | null) => {
            placeAbortRef.current?.abort();
            const controller = new AbortController();
            placeAbortRef.current = controller;

            try {
                const params = new URLSearchParams({ q: searchQuery, limit: "8" });
                if (division) {
                    const cleanDist = division.replace(/\s*\([^)]*\)/g, "").trim();
                    if (cleanDist) params.set("district", cleanDist);
                }
                const res = await fetch(`/api/places/search?${params.toString()}`, {
                    signal: controller.signal,
                });
                if (!res.ok || controller.signal.aborted) return;
                const data = (await res.json()) as {
                    matchedPlace?: PlaceSummary | null;
                    alternates?: PlaceFallbackPayload["alternates"];
                };
                if (controller.signal.aborted) return;
                if (data.matchedPlace && data.matchedPlace.nearestOffices?.length > 0) {
                    applyPlacePayload({
                        place: data.matchedPlace,
                        alternates: data.alternates ?? [],
                    });
                } else {
                    applyPlacePayload(null);
                }
            } catch (err) {
                if ((err as { name?: string })?.name !== "AbortError") {
                    applyPlacePayload(null);
                }
            }
        },
        [applyPlacePayload]
    );

    const loadPlaceBySlug = useCallback(
        async (slug: string) => {
            activeAbortRef.current?.abort();
            placeAbortRef.current?.abort();
            const controller = new AbortController();
            placeAbortRef.current = controller;
            setInitialLoading(true);
            setNearMe((prev) => (prev.active || prev.errorCode ? { active: false, locating: false, coords: null, errorCode: null, offices: [] } : prev));

            try {
                // Ensure office index is hydrated in background so cards have phone/hours/sub-offices
                void ensureLocalOfficeIndex();
                const res = await fetch(`/api/places/${encodeURIComponent(slug)}`, {
                    signal: controller.signal,
                });
                if (!res.ok || controller.signal.aborted) {
                    applyPlacePayload(null);
                    setOffices([]);
                    setTotal(0);
                    setNextCursor(null);
                    return;
                }
                const data = (await res.json()) as {
                    place?: PlaceSummary;
                    alternates?: PlaceFallbackPayload["alternates"];
                };
                if (controller.signal.aborted) return;
                if (data.place) {
                    setQuery(data.place.name);
                    setSuggestions([]);
                    setOffices([]);
                    setTotal(data.place.nearestOffices.length);
                    setNextCursor(null);
                    applyPlacePayload({
                        place: data.place,
                        alternates: data.alternates ?? [],
                    });
                } else {
                    applyPlacePayload(null);
                }
            } catch (err) {
                if ((err as { name?: string })?.name !== "AbortError") {
                    applyPlacePayload(null);
                }
            } finally {
                if (!controller.signal.aborted) {
                    setLoading(false);
                    setInitialLoading(false);
                }
            }
        },
        [applyPlacePayload]
    );

    const applySearchResponse = useCallback(
        (data: SearchResponse, append: boolean, offlineNotice: boolean) => {
            const incomingOffices = data?.offices || [];
            setIsOfflineFallback(offlineNotice);
            setOffices((prev) => {
                if (!append) return incomingOffices;
                const existingIds = new Set(prev.map((o) => o.id));
                const newOffices = incomingOffices.filter((o) => !existingIds.has(o.id));
                return [...prev, ...newOffices];
            });
            setTotal(data?.total || 0);
            setNextCursor(data?.nextCursor ?? null);
            if (!append) {
                setSuggestions(data?.suggestions ?? []);
                if (data.placeFallback) {
                    applyPlacePayload(data.placeFallback);
                }
            }
            setLoading(false);
            setInitialLoading(false);
        },
        [applyPlacePayload]
    );

    const fetchOffices = useCallback(
        async (
            searchQuery: string,
            letter: string | null,
            mode: SearchMode,
            service: string | null,
            cursor: number,
            append: boolean,
            extra: DirectoryExtraFilters = {}
        ) => {
            const division = extra.division ?? null;
            const officeType = extra.officeType ?? null;
            const is24Hour = Boolean(extra.is24Hour);
            const delivery = extra.delivery ?? null;
            const placeSlug = extra.placeSlug ?? null;

            if (placeSlug) {
                lastFetchedRef.current = {
                    q: searchQuery,
                    mode,
                    letter: null,
                    service: null,
                    division: null,
                    officeType: null,
                    is24Hour: false,
                    delivery: null,
                    placeSlug,
                };
                await loadPlaceBySlug(placeSlug);
                return;
            }

            if (!append) {
                activeAbortRef.current?.abort();
                placeAbortRef.current?.abort();
                applyPlacePayload(null);
            }

            if (cursor === 0) {
                lastFetchedRef.current = {
                    q: searchQuery,
                    mode,
                    letter,
                    service,
                    division,
                    officeType,
                    is24Hour,
                    delivery,
                    placeSlug: null,
                };
            }

            // Fast Path 1: Local office index already in memory (< 5ms, zero network wait!)
            const syncEngine = getLoadedOfficeIndexSync();
            if (syncEngine) {
                if (availableDivisions.length === 0 && syncEngine.divisions.length > 0) {
                    setAvailableDivisions(syncEngine.divisions);
                    setAvailableTypes(syncEngine.types);
                }
                const localRes = syncEngine.query({
                    q: searchQuery,
                    mode,
                    letter,
                    service,
                    division,
                    officeType,
                    is24Hour,
                    delivery,
                    cursor,
                    limit: PAGE_LIMIT,
                });
                applySearchResponse(localRes, append, false);
                if (!append && shouldTriggerVillageFallback(searchQuery, mode, cursor, localRes)) {
                    void lookupVillageFallbackAsync(searchQuery, division);
                }
                return;
            }

            // Fast Path 2: Hydrate local office index from IndexedDB / single compact fetch
            const controller = new AbortController();
            activeAbortRef.current = controller;

            if (cursor === 0) {
                setInitialLoading(true);
            } else {
                setLoading(true);
            }

            try {
                const engine = await ensureLocalOfficeIndex();
                if (controller.signal.aborted) return;

                if (engine) {
                    setAvailableDivisions(engine.divisions);
                    setAvailableTypes(engine.types);
                    const localRes = engine.query({
                        q: searchQuery,
                        mode,
                        letter,
                        service,
                        division,
                        officeType,
                        is24Hour,
                        delivery,
                        cursor,
                        limit: PAGE_LIMIT,
                    });
                    applySearchResponse(localRes, append, false);
                    if (!append && shouldTriggerVillageFallback(searchQuery, mode, cursor, localRes)) {
                        void lookupVillageFallbackAsync(searchQuery, division);
                    }
                    return;
                }

                // Fallback Path: Live server search API
                const params = new URLSearchParams();
                if (searchQuery) params.set("q", searchQuery);
                if (letter) params.set("letter", letter);
                if (service) params.set("service", service);
                if (division) params.set("division", division);
                if (officeType) params.set("type", officeType);
                if (is24Hour) params.set("is24Hour", "1");
                if (delivery) params.set("delivery", delivery);
                params.set("mode", mode);
                params.set("cursor", cursor.toString());
                params.set("limit", String(PAGE_LIMIT));

                const res = await fetch(`/api/offices?${params.toString()}`, {
                    signal: controller.signal,
                });
                if (!res.ok) throw new Error(`API Error: ${res.status}`);

                const data: SearchResponse = await res.json();
                if (controller.signal.aborted) return;

                const incomingOffices = data?.offices || [];
                if (incomingOffices.length > 0) {
                    saveOfficesToOfflineCache(incomingOffices);
                    if (typeof window !== "undefined") {
                        window.dispatchEvent(new CustomEvent("slpost-offline-cache-updated"));
                    }
                }

                applySearchResponse(data, append, false);
            } catch (err) {
                if ((err as { name?: string })?.name === "AbortError") return;
                const offlineMatches = searchOfflineOfficesCache({
                    q: searchQuery,
                    mode,
                    letter,
                    service,
                });
                if (offlineMatches.length > 0) {
                    applySearchResponse(
                        { offices: offlineMatches, total: offlineMatches.length, nextCursor: null },
                        false,
                        true
                    );
                } else {
                    applySearchResponse(
                        { offices: [], total: 0, nextCursor: null },
                        false,
                        typeof navigator !== "undefined" && !navigator.onLine
                    );
                }
            } finally {
                if (!controller.signal.aborted) {
                    setLoading(false);
                    setInitialLoading(false);
                }
            }
        },
        [applyPlacePayload, applySearchResponse, availableDivisions.length, loadPlaceBySlug, lookupVillageFallbackAsync]
    );

    const exitNearMe = useCallback(() => {
        setNearMe({
            active: false,
            locating: false,
            coords: null,
            errorCode: null,
            offices: [],
        });
    }, []);

    const triggerNearMe = useCallback(async () => {
        if (typeof navigator === "undefined" || !("geolocation" in navigator)) {
            setNearMe({
                active: false,
                locating: false,
                coords: null,
                errorCode: "unavailable",
                offices: [],
            });
            return;
        }

        setNearMe((prev) => ({ ...prev, locating: true, errorCode: null }));

        const resolveCoords = async (lat: number, lon: number) => {
            if (!isValidSriLankaCoord(lat, lon)) {
                setNearMe({
                    active: false,
                    locating: false,
                    coords: { lat, lon },
                    errorCode: "outside_lk",
                    offices: [],
                });
                return;
            }

            // Fast offline path via v5 compact office index
            const engine = getLoadedOfficeIndexSync() ?? (await ensureLocalOfficeIndex());
            if (engine) {
                const { offices: nearbyOffices } = engine.findNearby(lat, lon, {
                    limit: 12,
                    deliveryOnly: activeDelivery === "yes",
                });
                if (nearbyOffices.length > 0) {
                    applyPlacePayload(null);
                    setActivePlaceSlug(null);
                    setNearMe({
                        active: true,
                        locating: false,
                        coords: { lat, lon },
                        errorCode: null,
                        offices: nearbyOffices,
                    });
                    return;
                }
            }

            // Server fallback path
            try {
                const params = new URLSearchParams({
                    lat: lat.toFixed(6),
                    lng: lon.toFixed(6),
                    limit: "12",
                });
                if (activeDelivery === "yes") params.set("delivery", "yes");
                const res = await fetch(`/api/offices/nearby?${params.toString()}`);
                if (!res.ok) throw new Error("Nearby API failed");
                const data = (await res.json()) as {
                    outsideSriLanka?: boolean;
                    offices?: PostOffice[];
                };
                if (data.outsideSriLanka) {
                    setNearMe({
                        active: false,
                        locating: false,
                        coords: { lat, lon },
                        errorCode: "outside_lk",
                        offices: [],
                    });
                    return;
                }
                applyPlacePayload(null);
                setActivePlaceSlug(null);
                setNearMe({
                    active: true,
                    locating: false,
                    coords: { lat, lon },
                    errorCode: null,
                    offices: data.offices ?? [],
                });
            } catch {
                setNearMe({
                    active: false,
                    locating: false,
                    coords: null,
                    errorCode: "unavailable",
                    offices: [],
                });
            }
        };

        navigator.geolocation.getCurrentPosition(
            (pos) => {
                void resolveCoords(pos.coords.latitude, pos.coords.longitude);
            },
            (err) => {
                setNearMe({
                    active: false,
                    locating: false,
                    coords: null,
                    errorCode: err.code === err.PERMISSION_DENIED ? "denied" : "unavailable",
                    offices: [],
                });
            },
            { enableHighAccuracy: true, timeout: 10000, maximumAge: 60000 }
        );
    }, [activeDelivery, applyPlacePayload]);

    // Auto-trigger Near Me when landing on `/browse?nearMe=1`
    useEffect(() => {
        if (urlNearMe && !nearMeAutoTriggeredRef.current) {
            nearMeAutoTriggeredRef.current = true;
            void triggerNearMe();
        }
    }, [urlNearMe, triggerNearMe]);

    // Check village fallback on initial synchronous hydration if needed (e.g. direct link to /browse?q=Karachchi)
    useEffect(() => {
        if (
            syncInitialResult &&
            urlQuery &&
            !urlPlaceSlug &&
            shouldTriggerVillageFallback(urlQuery, urlMode, 0, syncInitialResult)
        ) {
            void lookupVillageFallbackAsync(urlQuery, urlDivision);
        }
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []);

    // Sync state with URL params
    useEffect(() => {
        setQuery(urlQuery);
        setSearchMode(urlMode);
        setActiveLetter(urlLetter);
        setActiveService(urlService);
        setActiveDivision(urlDivision);
        setActiveOfficeType(urlOfficeType);
        setOnly24Hour(urlIs24Hour);
        setActiveDelivery(urlDelivery);
        setActivePlaceSlug(urlPlaceSlug);

        const last = lastFetchedRef.current;
        if (
            last &&
            last.q === urlQuery &&
            last.mode === urlMode &&
            last.letter === urlLetter &&
            last.service === urlService &&
            last.division === urlDivision &&
            last.officeType === urlOfficeType &&
            last.is24Hour === urlIs24Hour &&
            last.delivery === urlDelivery &&
            last.placeSlug === urlPlaceSlug
        ) {
            return;
        }

        if (urlPlaceSlug) {
            lastFetchedRef.current = {
                q: urlQuery,
                mode: urlMode,
                letter: null,
                service: null,
                division: null,
                officeType: null,
                is24Hour: false,
                delivery: null,
                placeSlug: urlPlaceSlug,
            };
            void loadPlaceBySlug(urlPlaceSlug);
            return;
        }

        const syncEngine = getLoadedOfficeIndexSync();
        if (syncEngine) {
            setAvailableDivisions(syncEngine.divisions);
            setAvailableTypes(syncEngine.types);
            applyPlacePayload(null);
            lastFetchedRef.current = {
                q: urlQuery,
                mode: urlMode,
                letter: urlLetter,
                service: urlService,
                division: urlDivision,
                officeType: urlOfficeType,
                is24Hour: urlIs24Hour,
                delivery: urlDelivery,
                placeSlug: null,
            };
            const localRes = syncEngine.query({
                q: urlQuery,
                mode: urlMode,
                letter: urlLetter,
                service: urlService,
                division: urlDivision,
                officeType: urlOfficeType,
                is24Hour: urlIs24Hour,
                delivery: urlDelivery,
                cursor: 0,
                limit: PAGE_LIMIT,
            });
            applySearchResponse(localRes, false, false);
            if (shouldTriggerVillageFallback(urlQuery, urlMode, 0, localRes)) {
                void lookupVillageFallbackAsync(urlQuery, urlDivision);
            }
            return;
        }

        void fetchOffices(urlQuery, urlLetter, urlMode, urlService, 0, false, {
            division: urlDivision,
            officeType: urlOfficeType,
            is24Hour: urlIs24Hour,
            delivery: urlDelivery,
            placeSlug: null,
        });
    }, [
        urlQuery,
        urlMode,
        urlLetter,
        urlService,
        urlDivision,
        urlOfficeType,
        urlIs24Hour,
        urlDelivery,
        urlPlaceSlug,
        fetchOffices,
        applySearchResponse,
        applyPlacePayload,
        loadPlaceBySlug,
        lookupVillageFallbackAsync,
    ]);

    useEffect(() => {
        let timeoutId: NodeJS.Timeout | null = null;
        const saveScroll = () => {
            if (!isRestoringRef.current) {
                if (timeoutId) clearTimeout(timeoutId);
                timeoutId = setTimeout(() => {
                    sessionStorage.setItem("directory-scroll", window.scrollY.toString());
                }, 150);
            }
        };
        window.addEventListener("scroll", saveScroll, { passive: true });
        return () => {
            window.removeEventListener("scroll", saveScroll);
            if (timeoutId) clearTimeout(timeoutId);
        };
    }, []);

    return {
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
    };
}
