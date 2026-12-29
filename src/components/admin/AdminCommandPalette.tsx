"use client";

import * as React from "react";
import {
    Search,
    Building2,
    MapPin,
    FileText,
    ShieldCheck,
    Calculator,
    Code2,
    Users,
    Clock,
    Settings,
    ArrowRight,
    UserCheck,
    PlusCircle,
} from "lucide-react";
import { Sheet, SheetContent } from "@/components/shell/Sheet";
import { useRouter } from "@/navigation";
import { ensureLocalOfficeIndex } from "@/lib/office-index-client";
import { normalizePostalCode } from "@/lib/site";

interface ShortcutItem {
    href: string;
    label: string;
    hint: string;
    icon: React.ComponentType<{ className?: string }>;
    minRole?: "CONTRIBUTOR" | "MODERATOR" | "ADMIN" | "SUPER_ADMIN";
}

const SHORTCUTS: ShortcutItem[] = [
    { href: "/dashboard", label: "Mission Control", hint: "Overview, GPS pins & priority triage", icon: ShieldCheck, minRole: "MODERATOR" },
    { href: "/dashboard/offices", label: "Post Offices Directory", hint: "Search, GPS pin & edit 4,049 offices", icon: Building2 },
    { href: "/dashboard/places", label: "Villages & Places (66.5k)", hint: "Edit trilingual names, coords & recompute", icon: MapPin, minRole: "MODERATOR" },
    { href: "/dashboard/add", label: "Add Post Office", hint: "Create a new office listing", icon: PlusCircle, minRole: "ADMIN" },
    { href: "/dashboard/queue", label: "Moderation Studio", hint: "Visual diff edits, photos & reviews", icon: ShieldCheck, minRole: "MODERATOR" },
    { href: "/dashboard/news", label: "Newsroom Studio", hint: "Postal alerts, tariffs & guides", icon: FileText, minRole: "MODERATOR" },
    { href: "/dashboard/news/new", label: "Write New Dispatch", hint: "Publish alert or article", icon: FileText, minRole: "MODERATOR" },
    { href: "/dashboard/rates", label: "Postage Rates", hint: "Domestic, EMS & extra tariff tables", icon: Calculator, minRole: "ADMIN" },
    { href: "/dashboard/variables", label: "Site Variables", hint: "{{placeholder}} tags for articles", icon: Code2, minRole: "ADMIN" },
    { href: "/dashboard/users", label: "Users & Access", hint: "RBAC, suspend, revoke sessions & 2FA", icon: Users, minRole: "SUPER_ADMIN" },
    { href: "/dashboard/activity", label: "Audit Log", hint: "Filterable staff activity trail & CSV", icon: Clock, minRole: "MODERATOR" },
    { href: "/dashboard/profile", label: "My Profile & Devices", hint: "Saved items, 2FA, sessions & Beta", icon: UserCheck },
    { href: "/dashboard/system", label: "System & Backups", hint: "Global flags & JSON snapshot", icon: Settings, minRole: "SUPER_ADMIN" },
];

const ROLE_WEIGHT: Record<string, number> = {
    CONTRIBUTOR: 1,
    MODERATOR: 2,
    ADMIN: 3,
    SUPER_ADMIN: 4,
};

interface QuickOfficeResult {
    id: string;
    slug: string;
    name: string;
    postalCode: string;
}

interface QuickPlaceResult {
    slug: string;
    name: string;
    dsDivision: string;
    district: string;
    placeType: string;
}

export default function AdminCommandPalette({
    open,
    onOpenChange,
    userRole,
}: {
    open: boolean;
    onOpenChange: (open: boolean) => void;
    userRole: string;
}) {
    const router = useRouter();
    const [query, setQuery] = React.useState("");
    const [officeResults, setOfficeResults] = React.useState<QuickOfficeResult[]>([]);
    const [placeResults, setPlaceResults] = React.useState<QuickPlaceResult[]>([]);
    const roleLevel = ROLE_WEIGHT[userRole] ?? 1;
    const isStaff = roleLevel >= 2;

    React.useEffect(() => {
        if (!open) {
            setQuery("");
            setOfficeResults([]);
            setPlaceResults([]);
            return;
        }
        void ensureLocalOfficeIndex();
    }, [open]);

    React.useEffect(() => {
        const trimmed = query.trim();
        if (!open || trimmed.length < 2) {
            setOfficeResults([]);
            setPlaceResults([]);
            return;
        }
        let cancelled = false;

        void ensureLocalOfficeIndex().then((engine) => {
            if (cancelled || !engine) return;
            const matches = engine.query({ q: trimmed, limit: 5 }).offices.map((o) => ({
                id: o.id,
                slug: o.slug,
                name: o.name,
                postalCode: normalizePostalCode(o.postalCode),
            }));
            setOfficeResults(matches);
        });

        const placeTimer = setTimeout(async () => {
            if (!isStaff || cancelled) return;
            try {
                const res = await fetch(
                    `/api/admin/places?q=${encodeURIComponent(trimmed)}&limit=5`,
                    { cache: "no-store" }
                );
                if (res.ok && !cancelled) {
                    const data = (await res.json()) as { places?: QuickPlaceResult[] };
                    setPlaceResults(data.places || []);
                }
            } catch {
                // ignore
            }
        }, 200);

        return () => {
            cancelled = true;
            clearTimeout(placeTimer);
        };
    }, [open, query, isStaff]);

    const visibleShortcuts = React.useMemo(() => {
        const allowed = SHORTCUTS.filter((s) => !s.minRole || roleLevel >= ROLE_WEIGHT[s.minRole]);
        const qLower = query.trim().toLowerCase();
        if (!qLower) return allowed;
        return allowed.filter(
            (s) => s.label.toLowerCase().includes(qLower) || s.hint.toLowerCase().includes(qLower)
        );
    }, [query, roleLevel]);

    const navigateTo = (href: string) => {
        onOpenChange(false);
        router.push(href);
    };

    return (
        <Sheet open={open} onOpenChange={onOpenChange}>
            <SheetContent
                title="Command & Quick Search"
                description="Jump to any tool, search 4,049 post offices, or locate any of 66,533 villages"
                bodyClassName="space-y-4 pt-3"
            >
                <div className="relative">
                    <Search
                        className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground"
                        aria-hidden="true"
                    />
                    <input
                        type="search"
                        value={query}
                        onChange={(e) => setQuery(e.target.value)}
                        placeholder="Search screen, post office, postcode, or village..."
                        autoFocus
                        enterKeyHint="search"
                        className="h-11 w-full rounded-xl border border-border bg-background pl-10 pr-4 text-sm placeholder:text-muted-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/30"
                    />
                </div>

                {officeResults.length > 0 && (
                    <div>
                        <p className="font-mono text-[10px] font-bold uppercase tracking-wider text-muted-foreground mb-2">
                            Post Offices
                        </p>
                        <div className="space-y-1.5">
                            {officeResults.map((office) => (
                                <button
                                    key={office.id}
                                    type="button"
                                    onClick={() =>
                                        navigateTo(
                                            `/dashboard/offices?q=${encodeURIComponent(office.postalCode || office.name)}`
                                        )
                                    }
                                    className="flex min-h-[42px] w-full items-center justify-between gap-3 rounded-xl border border-border bg-card px-3 py-2 text-left hover:bg-muted/60 transition-colors"
                                >
                                    <div className="flex items-center gap-2.5 min-w-0">
                                        <Building2 className="h-4 w-4 text-primary shrink-0" />
                                        <div className="min-w-0">
                                            <p className="text-sm font-bold text-foreground truncate">
                                                {office.name}
                                            </p>
                                            <p className="font-mono text-xs text-muted-foreground">
                                                {office.postalCode || "No code"}
                                            </p>
                                        </div>
                                    </div>
                                    <ArrowRight className="h-4 w-4 shrink-0 text-muted-foreground" />
                                </button>
                            ))}
                        </div>
                    </div>
                )}

                {placeResults.length > 0 && (
                    <div>
                        <p className="font-mono text-[10px] font-bold uppercase tracking-wider text-muted-foreground mb-2">
                            Villages &amp; Places
                        </p>
                        <div className="space-y-1.5">
                            {placeResults.map((place) => (
                                <button
                                    key={place.slug}
                                    type="button"
                                    onClick={() =>
                                        navigateTo(`/dashboard/places?q=${encodeURIComponent(place.name)}`)
                                    }
                                    className="flex min-h-[42px] w-full items-center justify-between gap-3 rounded-xl border border-border bg-card px-3 py-2 text-left hover:bg-muted/60 transition-colors"
                                >
                                    <div className="flex items-center gap-2.5 min-w-0">
                                        <MapPin className="h-4 w-4 text-[#B88200] dark:text-[#F5B700] shrink-0" />
                                        <div className="min-w-0">
                                            <p className="text-sm font-bold text-foreground truncate">
                                                {place.name}
                                            </p>
                                            <p className="text-xs text-muted-foreground truncate">
                                                {place.dsDivision} · {place.district}
                                            </p>
                                        </div>
                                    </div>
                                    <ArrowRight className="h-4 w-4 shrink-0 text-muted-foreground" />
                                </button>
                            ))}
                        </div>
                    </div>
                )}

                <div>
                    <p className="font-mono text-[10px] font-bold uppercase tracking-wider text-muted-foreground mb-2">
                        Workspace Tools
                    </p>
                    <div className="space-y-1.5">
                        {visibleShortcuts.map((item) => {
                            const Icon = item.icon;
                            return (
                                <button
                                    key={item.href}
                                    type="button"
                                    onClick={() => navigateTo(item.href)}
                                    className="flex min-h-[42px] w-full items-center justify-between gap-3 rounded-xl border border-border bg-card px-3 py-2 text-left hover:bg-muted/60 transition-colors"
                                >
                                    <div className="flex items-center gap-3 min-w-0">
                                        <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-muted text-foreground">
                                            <Icon className="h-4 w-4" aria-hidden="true" />
                                        </span>
                                        <div className="min-w-0">
                                            <p className="text-sm font-bold text-foreground truncate">
                                                {item.label}
                                            </p>
                                            <p className="text-xs text-muted-foreground truncate">
                                                {item.hint}
                                            </p>
                                        </div>
                                    </div>
                                    <ArrowRight className="h-4 w-4 shrink-0 text-muted-foreground" />
                                </button>
                            );
                        })}
                        {visibleShortcuts.length === 0 &&
                            officeResults.length === 0 &&
                            placeResults.length === 0 && (
                                <p className="py-6 text-center text-sm text-muted-foreground">
                                    No matching screens, offices, or villages.
                                </p>
                            )}
                    </div>
                </div>
            </SheetContent>
        </Sheet>
    );
}
