import type { NearestOfficeResult, NearestOfficeRole } from "@/lib/geo-nearest";
import type { PlaceCoordPrecision, PlaceType } from "@/lib/place-search";
import type { SearchSuggestionHint } from "@/lib/office-search";

export type { NearestOfficeResult, NearestOfficeRole, PlaceCoordPrecision, PlaceType, SearchSuggestionHint };

export interface OfficeField {
    name: string;
    value: string;
}

export interface PostOffice {
    id: string;
    slug: string;
    name: string;
    postalCode: string;
    latitude?: number | null;
    longitude?: number | null;
    coordPrecision?: string | null;
    operatingHours?: string | null;
    services: string[];
    fields: OfficeField[];
    rmsc?: string | null;
    /** Populated when displayed as a nearest post office for a village or GPS Near Me lookup */
    distanceKm?: number;
    nearestRoles?: NearestOfficeRole[];
    controllingOffice?: {
        id: string;
        slug: string;
        name: string;
        postalCode?: string;
        shortCode?: string;
    } | null;
    controlledOffices?: {
        id: string;
        slug: string;
        name: string;
        postalCode: string;
        shortCode?: string;
        delivery?: string;
        type?: string;
    }[];
}

export interface PlaceSummary {
    slug: string;
    name: string;
    nameSi?: string | null;
    nameTa?: string | null;
    placeType: PlaceType;
    gnCode?: string | null;
    dsDivision: string;
    district: string;
    province: string;
    latitude: number;
    longitude: number;
    coordPrecision: PlaceCoordPrecision;
    indexable?: boolean;
    nearestOffices: NearestOfficeResult[];
}

export interface PlaceFallbackPayload {
    place: PlaceSummary;
    alternates: Array<{
        slug: string;
        name: string;
        nameSi?: string | null;
        nameTa?: string | null;
        placeType: PlaceType;
        dsDivision: string;
        district: string;
        province: string;
        nearestPostalCode?: string;
        nearestOfficeName?: string;
        nearestDistanceKm?: number;
    }>;
}

export interface SearchResponse {
    offices: PostOffice[];
    total: number;
    nextCursor: number | null;
    topMatchScore?: number | null;
    topMatchKind?: string | null;
    suggestions?: SearchSuggestionHint[];
    placeFallback?: PlaceFallbackPayload | null;
}

export type SearchMode = "name" | "division";

export const ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ".split("");
export const POPULAR_SEARCHES = ["Colombo", "Kandy", "Nugegoda", "Galle", "Matara", "Jaffna", "Kurunegala", "Negombo"];
export const SERVICE_TAGS = ["Foreign parcel unit", "postal complex", "regional sorting unit"];
