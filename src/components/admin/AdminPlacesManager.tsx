"use client";

import * as React from "react";
import { useSearchParams } from "next/navigation";
import {
    Search,
    MapPin,
    RefreshCw,
    Edit3,
    ChevronLeft,
    ChevronRight,
    Loader2,
    ExternalLink,
    Globe,
    CheckCircle2,
    Save,
    Navigation,
} from "lucide-react";
import { Link } from "@/navigation";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Sheet, SheetContent } from "@/components/shell/Sheet";
import { showNativeToast } from "@/components/shell/NativeToast";
import type { NearestOfficeResult } from "@/lib/geo-nearest";
import { cn } from "@/lib/utils";

const DISTRICTS = [
    "Ampara", "Anuradhapura", "Badulla", "Batticaloa", "Colombo",
    "Galle", "Gampaha", "Hambantota", "Jaffna", "Kalutara",
    "Kandy", "Kegalle", "Kilinochchi", "Kurunegala", "Mannar",
    "Matale", "Matara", "Moneragala", "Mullaitivu", "Nuwara Eliya",
    "Polonnaruwa", "Puttalam", "Ratnapura", "Trincomalee", "Vavuniya",
];

const PLACE_TYPES = [
    "DS_DIVISION",
    "TOWN",
    "SUBURB",
    "GN_DIVISION",
    "VILLAGE",
    "HAMLET",
    "ESTATE",
] as const;

interface PlaceRow {
    id: string;
    slug: string;
    name: string;
    nameSi: string | null;
    nameTa: string | null;
    placeType: string;
    gnCode: string | null;
    dsDivision: string;
    district: string;
    province: string;
    latitude: number;
    longitude: number;
    coordPrecision: string;
    population: number;
    indexable: boolean;
    nearestOffices: NearestOfficeResult[];
    updatedAt?: string;
}

interface AdminPlacesManagerProps {
    canEdit: boolean;
    stats: {
        totalPlaces: number;
        indexablePlaces: number;
        missingScriptPlaces: number;
    };
}

type QuickFilter = "all" | "indexable" | "missing_script";

export default function AdminPlacesManager({ canEdit, stats }: AdminPlacesManagerProps) {
    const searchParams = useSearchParams();
    const initialQ = searchParams.get("q") || "";

    const [places, setPlaces] = React.useState<PlaceRow[]>([]);
    const [total, setTotal] = React.useState(stats.totalPlaces);
    const [page, setPage] = React.useState(1);
    const [totalPages, setTotalPages] = React.useState(1);
    const [query, setQuery] = React.useState(initialQ);
    const [district, setDistrict] = React.useState("ALL");
    const [placeType, setPlaceType] = React.useState("ALL");
    const [quickFilter, setQuickFilter] = React.useState<QuickFilter>("all");
    const [loading, setLoading] = React.useState(true);

    // Editor drawer state
    const [editing, setEditing] = React.useState<PlaceRow | null>(null);
    const [editName, setEditName] = React.useState("");
    const [editNameSi, setEditNameSi] = React.useState("");
    const [editNameTa, setEditNameTa] = React.useState("");
    const [editDs, setEditDs] = React.useState("");
    const [editDistrict, setEditDistrict] = React.useState("");
    const [editProvince, setEditProvince] = React.useState("");
    const [editType, setEditType] = React.useState("VILLAGE");
    const [editLat, setEditLat] = React.useState("");
    const [editLon, setEditLon] = React.useState("");
    const [editPrecision, setEditPrecision] = React.useState("EXACT_POINT");
    const [editPop, setEditPop] = React.useState("0");
    const [editIndexable, setEditIndexable] = React.useState(false);
    const [saving, setSaving] = React.useState(false);
    const [recomputingSlug, setRecomputingSlug] = React.useState<string | null>(null);

    const fetchPlaces = React.useCallback(async () => {
        setLoading(true);
        try {
            const sp = new URLSearchParams({
                page: String(page),
                limit: "25",
            });
            if (query.trim()) sp.set("q", query.trim());
            if (district !== "ALL") sp.set("district", district);
            if (placeType !== "ALL") sp.set("placeType", placeType);
            if (quickFilter === "indexable") sp.set("indexable", "1");
            if (quickFilter === "missing_script") sp.set("missingScript", "1");

            const res = await fetch(`/api/admin/places?${sp.toString()}`, { cache: "no-store" });
            if (res.ok) {
                const data = (await res.json()) as {
                    places: PlaceRow[];
                    total: number;
                    totalPages: number;
                };
                setPlaces(data.places || []);
                setTotal(data.total || 0);
                setTotalPages(data.totalPages || 1);
            }
        } catch {
            showNativeToast("Failed to load places");
        } finally {
            setLoading(false);
        }
    }, [page, query, district, placeType, quickFilter]);

    React.useEffect(() => {
        const timer = setTimeout(() => {
            void fetchPlaces();
        }, 220);
        return () => clearTimeout(timer);
    }, [fetchPlaces]);

    const openEditor = (p: PlaceRow) => {
        setEditing(p);
        setEditName(p.name);
        setEditNameSi(p.nameSi || "");
        setEditNameTa(p.nameTa || "");
        setEditDs(p.dsDivision);
        setEditDistrict(p.district);
        setEditProvince(p.province);
        setEditType(p.placeType);
        setEditLat(String(p.latitude));
        setEditLon(String(p.longitude));
        setEditPrecision(p.coordPrecision);
        setEditPop(String(p.population || 0));
        setEditIndexable(Boolean(p.indexable));
    };

    const handleSavePlace = async (recomputeNearest: boolean) => {
        if (!editing) return;
        const latNum = parseFloat(editLat);
        const lonNum = parseFloat(editLon);
        if (!Number.isFinite(latNum) || !Number.isFinite(lonNum)) {
            showNativeToast("Enter valid latitude and longitude");
            return;
        }
        setSaving(true);
        try {
            const res = await fetch(`/api/admin/places/${encodeURIComponent(editing.slug)}`, {
                method: "PATCH",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    name: editName.trim(),
                    nameSi: editNameSi.trim() || null,
                    nameTa: editNameTa.trim() || null,
                    dsDivision: editDs.trim(),
                    district: editDistrict.trim(),
                    province: editProvince.trim(),
                    placeType: editType,
                    latitude: latNum,
                    longitude: lonNum,
                    coordPrecision: editPrecision,
                    population: Math.max(0, parseInt(editPop, 10) || 0),
                    indexable: editIndexable,
                    recomputeNearest,
                }),
            });
            const data = (await res.json()) as { place?: PlaceRow; error?: string };
            if (!res.ok) {
                showNativeToast(data.error || "Failed to save place");
                return;
            }
            if (data.place) {
                setPlaces((prev) =>
                    prev.map((row) => (row.slug === editing.slug ? { ...row, ...data.place! } : row))
                );
                setEditing({ ...editing, ...data.place });
            }
            showNativeToast(
                recomputeNearest
                    ? "Place updated & Top-5 nearest post offices recomputed"
                    : "Place updated"
            );
        } catch {
            showNativeToast("Network error saving place");
        } finally {
            setSaving(false);
        }
    };

    const handleQuickRecompute = async (p: PlaceRow) => {
        setRecomputingSlug(p.slug);
        try {
            const res = await fetch(`/api/admin/places/${encodeURIComponent(p.slug)}`, {
                method: "POST",
            });
            const data = (await res.json()) as {
                nearestOffices?: NearestOfficeResult[];
                error?: string;
            };
            if (res.ok && data.nearestOffices) {
                setPlaces((prev) =>
                    prev.map((row) =>
                        row.slug === p.slug ? { ...row, nearestOffices: data.nearestOffices! } : row
                    )
                );
                showNativeToast(`Recomputed nearest offices for ${p.name}`);
            } else {
                showNativeToast(data.error || "Failed to recompute");
            }
        } catch {
            showNativeToast("Network error recomputing nearest offices");
        } finally {
            setRecomputingSlug(null);
        }
    };

    return (
        <div className="space-y-5">
            {/* Header & KPI Strip */}
            <header className="flex flex-col sm:flex-row sm:items-end justify-between gap-3">
                <div>
                    <span className="inline-flex items-center rounded-full border border-[#F5B700]/40 bg-[#F5B700]/15 px-2.5 py-0.5 font-mono text-[10px] font-bold uppercase tracking-wider text-[#7A5400] dark:text-[#F5B700]">
                        All-Sri Lanka Geographic Index
                    </span>
                    <h1 className="font-heading text-2xl sm:text-3xl font-extrabold tracking-tight mt-2">
                        Villages &amp; Places Manager
                    </h1>
                    <p className="text-sm text-muted-foreground mt-0.5">
                        Inspect trilingual names, GPS coordinates, Tier-1 SEO hubs, and recompute nearest Post Offices.
                    </p>
                </div>
            </header>

            <div className="grid grid-cols-2 sm:grid-cols-3 gap-3">
                <div className="rounded-2xl border border-border bg-card p-4 shadow-xs">
                    <p className="text-xs font-semibold text-muted-foreground">Total Places</p>
                    <p className="font-heading text-2xl font-extrabold mt-1">
                        {stats.totalPlaces.toLocaleString()}
                    </p>
                </div>
                <div className="rounded-2xl border border-border bg-card p-4 shadow-xs">
                    <p className="text-xs font-semibold text-muted-foreground">Tier-1 Indexed</p>
                    <p className="font-heading text-2xl font-extrabold text-emerald-700 dark:text-emerald-400 mt-1">
                        {stats.indexablePlaces.toLocaleString()}
                    </p>
                </div>
                <div className="rounded-2xl border border-border bg-card p-4 shadow-xs">
                    <p className="text-xs font-semibold text-muted-foreground">Missing SI / TA</p>
                    <p className="font-heading text-2xl font-extrabold text-amber-700 dark:text-amber-400 mt-1">
                        {stats.missingScriptPlaces.toLocaleString()}
                    </p>
                </div>
            </div>

            {/* Filters Bar */}
            <div className="rounded-2xl border border-border bg-card p-4 shadow-xs space-y-3">
                <div className="grid grid-cols-1 md:grid-cols-[1fr_190px_170px] gap-3">
                    <div className="relative">
                        <Search className="w-4 h-4 text-muted-foreground absolute left-3.5 top-3.5" />
                        <Input
                            value={query}
                            onChange={(e) => {
                                setQuery(e.target.value);
                                setPage(1);
                            }}
                            placeholder="Search village, Sinhala/Tamil name, DS division, or GN code..."
                            className="pl-10 h-11 rounded-xl bg-background"
                        />
                    </div>
                    <select
                        value={district}
                        onChange={(e) => {
                            setDistrict(e.target.value);
                            setPage(1);
                        }}
                        aria-label="Filter by district"
                        className="h-11 rounded-xl border border-input bg-background px-3 text-sm"
                    >
                        <option value="ALL">All 25 Districts</option>
                        {DISTRICTS.map((d) => (
                            <option key={d} value={d}>
                                {d}
                            </option>
                        ))}
                    </select>
                    <select
                        value={placeType}
                        onChange={(e) => {
                            setPlaceType(e.target.value);
                            setPage(1);
                        }}
                        aria-label="Filter by place type"
                        className="h-11 rounded-xl border border-input bg-background px-3 text-sm"
                    >
                        <option value="ALL">All Types</option>
                        {PLACE_TYPES.map((t) => (
                            <option key={t} value={t}>
                                {t.replace("_", " ")}
                            </option>
                        ))}
                    </select>
                </div>

                <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex flex-wrap gap-1.5">
                        {(
                            [
                                { id: "all", label: "All Places" },
                                { id: "indexable", label: "Tier-1 Indexable" },
                                { id: "missing_script", label: "Missing Sinhala/Tamil" },
                            ] as Array<{ id: QuickFilter; label: string }>
                        ).map((chip) => (
                            <button
                                key={chip.id}
                                type="button"
                                onClick={() => {
                                    setQuickFilter(chip.id);
                                    setPage(1);
                                }}
                                className={cn(
                                    "rounded-xl px-3 py-1.5 text-xs font-semibold transition-colors",
                                    quickFilter === chip.id
                                        ? "bg-primary text-primary-foreground"
                                        : "bg-muted text-muted-foreground hover:text-foreground"
                                )}
                            >
                                {chip.label}
                            </button>
                        ))}
                    </div>
                    <p className="font-mono text-xs text-muted-foreground">
                        {total.toLocaleString()} matching place{total === 1 ? "" : "s"}
                    </p>
                </div>
            </div>

            {/* Results Table */}
            <div className="rounded-2xl border border-border bg-card shadow-xs overflow-hidden">
                {loading ? (
                    <div className="p-12 flex items-center justify-center gap-2 text-sm text-muted-foreground">
                        <Loader2 className="w-5 h-5 animate-spin text-primary" />
                        <span>Loading places...</span>
                    </div>
                ) : places.length === 0 ? (
                    <div className="p-12 text-center space-y-2">
                        <MapPin className="w-9 h-9 text-muted-foreground/40 mx-auto" />
                        <p className="text-sm font-bold">No matching villages or places found</p>
                        <p className="text-xs text-muted-foreground">
                            Try clearing a filter or searching by English, Sinhala, or Tamil name.
                        </p>
                    </div>
                ) : (
                    <div className="divide-y divide-border">
                        {places.map((p) => {
                            const topNearest = Array.isArray(p.nearestOffices)
                                ? p.nearestOffices[0]
                                : undefined;
                            return (
                                <div
                                    key={p.id}
                                    className="px-4 sm:px-5 py-3.5 flex flex-col sm:flex-row sm:items-center justify-between gap-3 hover:bg-muted/30 transition-colors"
                                >
                                    <div className="min-w-0 space-y-1">
                                        <div className="flex flex-wrap items-center gap-1.5">
                                            <span className="rounded bg-muted px-1.5 py-0.5 font-mono text-[10px] font-bold uppercase text-muted-foreground">
                                                {p.placeType.replace("_", " ")}
                                            </span>
                                            {p.indexable && (
                                                <span className="inline-flex items-center gap-1 rounded bg-emerald-500/15 px-1.5 py-0.5 font-mono text-[10px] font-bold text-emerald-700 dark:text-emerald-400">
                                                    <Globe className="w-3 h-3" /> Tier-1 SEO
                                                </span>
                                            )}
                                            {p.gnCode && (
                                                <span className="font-mono text-[10px] text-muted-foreground">
                                                    GN {p.gnCode}
                                                </span>
                                            )}
                                        </div>
                                        <div className="flex flex-wrap items-baseline gap-2">
                                            <p className="text-sm font-bold text-foreground">
                                                {p.name}
                                            </p>
                                            {(p.nameSi || p.nameTa) && (
                                                <p className="text-xs text-muted-foreground">
                                                    {[p.nameSi, p.nameTa].filter(Boolean).join(" · ")}
                                                </p>
                                            )}
                                        </div>
                                        <p className="text-xs text-muted-foreground">
                                            {p.dsDivision} · {p.district} District ·{" "}
                                            <span className="font-mono">
                                                {p.latitude.toFixed(4)}, {p.longitude.toFixed(4)}
                                            </span>
                                        </p>
                                        {topNearest && (
                                            <p className="text-xs text-emerald-700 dark:text-emerald-400 font-medium flex items-center gap-1">
                                                <Navigation className="w-3 h-3 shrink-0" />
                                                <span>
                                                    Nearest: <strong>{topNearest.name}</strong> (
                                                    {topNearest.postalCode ||
                                                        topNearest.controllingOffice?.postalCode ||
                                                        "—"}
                                                    ) · {topNearest.distanceKm} km
                                                </span>
                                            </p>
                                        )}
                                    </div>

                                    <div className="flex items-center gap-1.5 shrink-0">
                                        <Link
                                            href={`/place/${p.slug}`}
                                            target="_blank"
                                            className="inline-flex h-9 w-9 items-center justify-center rounded-xl border border-border bg-background text-muted-foreground hover:text-foreground"
                                            title="Open public place page"
                                        >
                                            <ExternalLink className="w-4 h-4" />
                                        </Link>
                                        <Button
                                            type="button"
                                            variant="outline"
                                            size="sm"
                                            disabled={recomputingSlug === p.slug}
                                            onClick={() => void handleQuickRecompute(p)}
                                            title="Recompute Top-5 nearest post offices"
                                            className="h-9 rounded-xl text-xs font-semibold gap-1.5"
                                        >
                                            <RefreshCw
                                                className={cn(
                                                    "w-3.5 h-3.5",
                                                    recomputingSlug === p.slug && "animate-spin"
                                                )}
                                            />
                                            <span className="hidden sm:inline">Recompute</span>
                                        </Button>
                                        {canEdit && (
                                            <Button
                                                type="button"
                                                size="sm"
                                                onClick={() => openEditor(p)}
                                                className="h-9 rounded-xl text-xs font-bold gap-1.5"
                                            >
                                                <Edit3 className="w-3.5 h-3.5" />
                                                <span>Edit</span>
                                            </Button>
                                        )}
                                    </div>
                                </div>
                            );
                        })}
                    </div>
                )}

                {/* Pagination */}
                {totalPages > 1 && (
                    <div className="border-t border-border px-4 py-3 flex items-center justify-between bg-muted/20">
                        <span className="font-mono text-xs text-muted-foreground">
                            Page {page} of {totalPages.toLocaleString()}
                        </span>
                        <div className="flex items-center gap-2">
                            <Button
                                type="button"
                                variant="outline"
                                size="sm"
                                disabled={page <= 1}
                                onClick={() => setPage((p) => Math.max(1, p - 1))}
                                className="h-9 rounded-xl"
                            >
                                <ChevronLeft className="w-4 h-4" />
                            </Button>
                            <Button
                                type="button"
                                variant="outline"
                                size="sm"
                                disabled={page >= totalPages}
                                onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                                className="h-9 rounded-xl"
                            >
                                <ChevronRight className="w-4 h-4" />
                            </Button>
                        </div>
                    </div>
                )}
            </div>

            {/* Slide-Over Place Editor Sheet */}
            <Sheet open={!!editing} onOpenChange={(open) => !open && setEditing(null)}>
                <SheetContent
                    title={editing ? `Edit ${editing.name}` : "Edit Place"}
                    description={editing ? `Slug: /place/${editing.slug}` : ""}
                    bodyClassName="space-y-4"
                    footer={
                        <div className="flex flex-col sm:flex-row sm:justify-end gap-2">
                            <Button
                                type="button"
                                variant="outline"
                                disabled={saving}
                                onClick={() => void handleSavePlace(false)}
                                className="h-10 rounded-xl font-semibold"
                            >
                                <Save className="w-4 h-4 mr-1.5" />
                                Save Changes
                            </Button>
                            <Button
                                type="button"
                                disabled={saving}
                                onClick={() => void handleSavePlace(true)}
                                className="h-10 rounded-xl font-bold"
                            >
                                {saving ? (
                                    <Loader2 className="w-4 h-4 mr-1.5 animate-spin" />
                                ) : (
                                    <RefreshCw className="w-4 h-4 mr-1.5" />
                                )}
                                Save &amp; Recompute Nearest POs
                            </Button>
                        </div>
                    }
                >
                    <div className="space-y-3.5">
                        <div>
                            <label className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1">
                                English Name
                            </label>
                            <Input
                                value={editName}
                                onChange={(e) => setEditName(e.target.value)}
                                className="h-10 rounded-xl bg-background"
                            />
                        </div>
                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                            <div>
                                <label className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1">
                                    Sinhala Name (සිංහල)
                                </label>
                                <Input
                                    value={editNameSi}
                                    onChange={(e) => setEditNameSi(e.target.value)}
                                    className="h-10 rounded-xl bg-background"
                                />
                            </div>
                            <div>
                                <label className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1">
                                    Tamil Name (தமிழ்)
                                </label>
                                <Input
                                    value={editNameTa}
                                    onChange={(e) => setEditNameTa(e.target.value)}
                                    className="h-10 rounded-xl bg-background"
                                />
                            </div>
                        </div>

                        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                            <div>
                                <label className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1">
                                    DS Division
                                </label>
                                <Input
                                    value={editDs}
                                    onChange={(e) => setEditDs(e.target.value)}
                                    className="h-10 rounded-xl bg-background"
                                />
                            </div>
                            <div>
                                <label className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1">
                                    District
                                </label>
                                <Input
                                    value={editDistrict}
                                    onChange={(e) => setEditDistrict(e.target.value)}
                                    className="h-10 rounded-xl bg-background"
                                />
                            </div>
                            <div>
                                <label className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1">
                                    Province
                                </label>
                                <Input
                                    value={editProvince}
                                    onChange={(e) => setEditProvince(e.target.value)}
                                    className="h-10 rounded-xl bg-background"
                                />
                            </div>
                        </div>

                        <div className="grid grid-cols-2 gap-3">
                            <div>
                                <label className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1">
                                    Latitude
                                </label>
                                <Input
                                    type="number"
                                    step="0.000001"
                                    value={editLat}
                                    onChange={(e) => setEditLat(e.target.value)}
                                    className="h-10 rounded-xl font-mono bg-background"
                                />
                            </div>
                            <div>
                                <label className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1">
                                    Longitude
                                </label>
                                <Input
                                    type="number"
                                    step="0.000001"
                                    value={editLon}
                                    onChange={(e) => setEditLon(e.target.value)}
                                    className="h-10 rounded-xl font-mono bg-background"
                                />
                            </div>
                        </div>

                        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                            <div>
                                <label className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1">
                                    Place Type
                                </label>
                                <select
                                    value={editType}
                                    onChange={(e) => setEditType(e.target.value)}
                                    className="w-full h-11 rounded-xl border border-input bg-background px-2.5 text-base sm:text-xs"
                                >
                                    {PLACE_TYPES.map((t) => (
                                        <option key={t} value={t}>
                                            {t}
                                        </option>
                                    ))}
                                </select>
                            </div>
                            <div>
                                <label className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1">
                                    Precision
                                </label>
                                <select
                                    value={editPrecision}
                                    onChange={(e) => setEditPrecision(e.target.value)}
                                    className="w-full h-10 rounded-xl border border-input bg-background px-2.5 text-xs"
                                >
                                    <option value="EXACT_POINT">EXACT_POINT</option>
                                    <option value="GN_CENTROID">GN_CENTROID</option>
                                    <option value="DS_CENTROID">DS_CENTROID</option>
                                </select>
                            </div>
                            <div>
                                <label className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1">
                                    Population
                                </label>
                                <Input
                                    type="number"
                                    value={editPop}
                                    onChange={(e) => setEditPop(e.target.value)}
                                    className="h-10 rounded-xl font-mono bg-background"
                                />
                            </div>
                        </div>

                        <label className="flex items-center justify-between gap-3 rounded-xl border border-border bg-muted/30 p-3 cursor-pointer">
                            <div>
                                <p className="text-xs font-bold text-foreground">
                                    Tier-1 Sitemap Indexable Hub
                                </p>
                                <p className="text-[11px] text-muted-foreground">
                                    Allow search engines to index /place/{editing?.slug} in XML sitemaps.
                                </p>
                            </div>
                            <input
                                type="checkbox"
                                checked={editIndexable}
                                onChange={(e) => setEditIndexable(e.target.checked)}
                                className="h-4 w-4 accent-primary"
                            />
                        </label>

                        {editing && Array.isArray(editing.nearestOffices) && editing.nearestOffices.length > 0 && (
                            <div className="rounded-xl border border-border bg-background p-3.5 space-y-2">
                                <p className="font-mono text-[10px] font-bold uppercase tracking-wider text-muted-foreground flex items-center gap-1.5">
                                    <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600" />
                                    Precomputed Top-{editing.nearestOffices.length} Nearest Post Offices
                                </p>
                                <div className="space-y-1.5">
                                    {editing.nearestOffices.map((n, i) => (
                                        <div
                                            key={`${n.slug}-${i}`}
                                            className="flex items-center justify-between text-xs py-1 border-b border-border/50 last:border-b-0"
                                        >
                                            <span className="font-semibold">
                                                {i + 1}. {n.name}
                                                {n.controllingOffice?.postalCode && !n.postalCode
                                                    ? ` (via ${n.controllingOffice.name})`
                                                    : ""}
                                            </span>
                                            <span className="font-mono text-muted-foreground">
                                                {n.postalCode || n.controllingOffice?.postalCode || "—"} ·{" "}
                                                {n.distanceKm} km
                                            </span>
                                        </div>
                                    ))}
                                </div>
                            </div>
                        )}
                    </div>
                </SheetContent>
            </Sheet>
        </div>
    );
}
