"use client";

import * as React from "react";
import { useSession, signOut } from "next-auth/react";
import { useInstantLocale, type AppLocale } from "@/context/InstantLocaleContext";
import { useCurrency } from "@/context/CurrencyContext";
import {
    Award,
    Bookmark,
    Building2,
    Camera,
    CheckCircle2,
    Clock,
    Copy,
    Edit3,
    FileText,
    Globe,
    Laptop,
    Loader2,
    LogOut,
    MapPin,
    Phone,
    Save,
    Search,
    Settings,
    ShieldCheck,
    ShieldAlert,
    Smartphone,
    Sparkles,
    Star,
    Trash2,
    User,
    X,
    XCircle,
} from "lucide-react";
import { Link } from "@/navigation";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { showNativeToast } from "@/components/shell/NativeToast";
import ChangePasswordForm from "@/app/[locale]/dashboard/profile/ChangePasswordForm";
import TwoFactorAuthManager from "@/app/[locale]/dashboard/profile/TwoFactorAuthManager";
import BetaFeaturesManager from "@/app/[locale]/dashboard/profile/BetaFeaturesManager";
import type { ContributorTierSummary } from "@/lib/contributor-tiers";
import { cn } from "@/lib/utils";

const SRI_LANKA_DISTRICTS = [
    "Ampara",
    "Anuradhapura",
    "Badulla",
    "Batticaloa",
    "Colombo",
    "Galle",
    "Gampaha",
    "Hambantota",
    "Jaffna",
    "Kalutara",
    "Kandy",
    "Kegalle",
    "Kilinochchi",
    "Kurunegala",
    "Mannar",
    "Matale",
    "Matara",
    "Moneragala",
    "Mullaitivu",
    "Nuwara Eliya",
    "Polonnaruwa",
    "Puttalam",
    "Ratnapura",
    "Trincomalee",
    "Vavuniya",
];

export interface ProfileHubData {
    id: string;
    name: string;
    email: string;
    role: string;
    status: string;
    avatarUrl: string | null;
    bio: string | null;
    district: string | null;
    phone: string | null;
    preferredLocale: string;
    preferredCurrency: string;
    emailVerified: boolean;
    twoFactorEnabled: boolean;
    backupCodeCount: number;
    mailRoutingBetaEnabled: boolean;
    mailRoutingBetaAvailable: boolean;
    mailRoutingSelfOptIn: boolean;
    lastLoginAt: string | null;
    createdAt: string;
    postOfficeId: string | null;
    homePostOffice: {
        id: string;
        slug: string;
        name: string;
        postalCode: string;
        rmsc: string | null;
    } | null;
}

export interface BookmarkItem {
    id: string;
    targetType: string;
    targetSlug: string;
    label: string;
    subtitle: string | null;
    postalCode: string | null;
    createdAt: string;
}

export interface SessionItem {
    id: string;
    platform: string;
    deviceName: string;
    ipAddress: string | null;
    lastActiveAt: string;
    createdAt: string;
    expiresAt: string;
    isCurrent: boolean;
}

export interface ContributionItem {
    id: string;
    type: string;
    status: string;
    reason: string | null;
    moderatorNote: string | null;
    changes: string;
    createdAt: string;
    postOffice: {
        id: string;
        slug: string;
        name: string;
        postalCode: string;
    } | null;
}

interface ProfileHubClientProps {
    initialProfile: ProfileHubData;
    initialStats: {
        totalEdits: number;
        approvedEdits: number;
        pendingEdits: number;
        rejectedEdits: number;
        bookmarksCount: number;
        activeSessionsCount: number;
    };
    initialReputation: ContributorTierSummary;
    initialBookmarks: BookmarkItem[];
    initialSessions: SessionItem[];
    initialContributions: ContributionItem[];
    initialTab?: string;
}

type TabKey = "overview" | "edit" | "contributions" | "security" | "preferences";

function formatRelativeDate(iso: string | null | undefined): string {
    if (!iso) return "Never";
    const diffMs = Date.now() - new Date(iso).getTime();
    const mins = Math.floor(diffMs / 60000);
    if (mins < 2) return "Just now";
    if (mins < 60) return `${mins}m ago`;
    const hours = Math.floor(mins / 60);
    if (hours < 24) return `${hours}h ago`;
    const days = Math.floor(hours / 24);
    if (days < 30) return `${days}d ago`;
    return new Date(iso).toLocaleDateString();
}

function roleBadgeStyle(role: string) {
    switch (role) {
        case "SUPER_ADMIN":
            return "bg-[#B4161B] text-white border-[#B4161B]";
        case "ADMIN":
            return "bg-[#F5B700]/20 text-[#6B4A00] dark:text-[#F5B700] border-[#F5B700]/50";
        case "MODERATOR":
            return "bg-emerald-600/15 text-emerald-800 dark:text-emerald-300 border-emerald-600/30";
        default:
            return "bg-muted text-foreground border-border";
    }
}

export default function ProfileHubClient({
    initialProfile,
    initialStats,
    initialReputation,
    initialBookmarks,
    initialSessions,
    initialContributions,
    initialTab,
}: ProfileHubClientProps) {
    const { update: updateSession } = useSession();
    const { setLocale: setClientLocale } = useInstantLocale();
    const { setCurrency: setClientCurrency } = useCurrency();
    const isStaff = ["MODERATOR", "ADMIN", "SUPER_ADMIN"].includes(initialProfile.role);

    const mapInitialTab = (tab?: string): TabKey => {
        if (tab === "edit") return "edit";
        if (tab === "contributions") return "contributions";
        if (tab === "security" || tab === "2fa" || tab === "devices") return "security";
        if (tab === "preferences" || tab === "beta") return "preferences";
        return "overview";
    };

    const [activeTab, setActiveTab] = React.useState<TabKey>(() => mapInitialTab(initialTab));
    const [profile, setProfile] = React.useState<ProfileHubData>(initialProfile);
    const [bookmarks, setBookmarks] = React.useState<BookmarkItem[]>(initialBookmarks);
    const [sessions, setSessions] = React.useState<SessionItem[]>(initialSessions);
    const [contributions] = React.useState<ContributionItem[]>(initialContributions);
    const [contribFilter, setContribFilter] = React.useState<string>("ALL");

    // Edit profile state
    const [name, setName] = React.useState(profile.name);
    const [bio, setBio] = React.useState(profile.bio || "");
    const [district, setDistrict] = React.useState(profile.district || "");
    const [phone, setPhone] = React.useState(profile.phone || "");
    const [selectedOffice, setSelectedOffice] = React.useState(profile.homePostOffice);
    const [officeQuery, setOfficeQuery] = React.useState("");
    const [officeResults, setOfficeResults] = React.useState<
        Array<{ id: string; slug: string; name: string; postalCode: string; rmsc: string | null }>
    >([]);
    const [searchingOffice, setSearchingOffice] = React.useState(false);
    const [savingProfile, setSavingProfile] = React.useState(false);

    // Preferences state
    const [preferredLocale, setPreferredLocale] = React.useState(profile.preferredLocale || "en");
    const [preferredCurrency, setPreferredCurrency] = React.useState(
        profile.preferredCurrency || "LKR"
    );
    const [savingPrefs, setSavingPrefs] = React.useState(false);

    // Session actions
    const [revokingId, setRevokingId] = React.useState<string | null>(null);
    const [revokingAll, setRevokingAll] = React.useState(false);

    // Live Home Post Office picker search
    React.useEffect(() => {
        const trimmed = officeQuery.trim();
        if (trimmed.length < 2) {
            setOfficeResults([]);
            return;
        }
        const timer = setTimeout(async () => {
            setSearchingOffice(true);
            try {
                const res = await fetch(
                    `/api/admin/offices?q=${encodeURIComponent(trimmed)}&limit=6`,
                    { cache: "no-store" }
                );
                if (res.ok) {
                    const data = (await res.json()) as {
                        offices?: Array<{
                            id: string;
                            slug: string;
                            name: string;
                            postalCode: string;
                            rmsc: string | null;
                        }>;
                    };
                    setOfficeResults(data.offices || []);
                }
            } catch {
                // ignore
            } finally {
                setSearchingOffice(false);
            }
        }, 250);
        return () => clearTimeout(timer);
    }, [officeQuery]);

    const handleSaveProfile = async (e: React.FormEvent) => {
        e.preventDefault();
        setSavingProfile(true);
        try {
            const res = await fetch("/api/user/profile", {
                method: "PATCH",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    name: name.trim(),
                    bio: bio.trim() || null,
                    district: district || null,
                    phone: phone.trim() || null,
                    postOfficeId: selectedOffice?.id || null,
                }),
            });
            const data = (await res.json()) as {
                profile?: Partial<ProfileHubData>;
                error?: string;
            };
            if (!res.ok) {
                showNativeToast(data.error || "Failed to update profile");
                return;
            }
            setProfile((prev) => ({
                ...prev,
                name: data.profile?.name ?? name.trim(),
                bio: data.profile?.bio ?? (bio.trim() || null),
                district: data.profile?.district ?? (district || null),
                phone: data.profile?.phone ?? (phone.trim() || null),
                postOfficeId: selectedOffice?.id || null,
                homePostOffice: selectedOffice,
            }));
            await updateSession();
            showNativeToast("Profile updated");
        } catch {
            showNativeToast("Network error saving profile");
        } finally {
            setSavingProfile(false);
        }
    };

    const handleSavePreferences = async () => {
        setSavingPrefs(true);
        try {
            const res = await fetch("/api/user/profile", {
                method: "PATCH",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    preferredLocale,
                    preferredCurrency,
                }),
            });
            if (!res.ok) {
                showNativeToast("Could not save preferences");
                return;
            }
            setProfile((prev) => ({
                ...prev,
                preferredLocale,
                preferredCurrency,
            }));
            if (preferredLocale === "en" || preferredLocale === "si" || preferredLocale === "ta") {
                setClientLocale(preferredLocale as AppLocale);
            }
            if (preferredCurrency === "LKR" || preferredCurrency === "USD") {
                setClientCurrency(preferredCurrency);
            }
            showNativeToast("Preferences synced across devices");
        } catch {
            showNativeToast("Network error saving preferences");
        } finally {
            setSavingPrefs(false);
        }
    };

    const handleRemoveBookmark = async (id: string) => {
        const prev = bookmarks;
        setBookmarks((items) => items.filter((b) => b.id !== id));
        try {
            const res = await fetch(`/api/user/bookmarks?id=${encodeURIComponent(id)}`, {
                method: "DELETE",
            });
            if (!res.ok) {
                setBookmarks(prev);
                showNativeToast("Failed to remove bookmark");
            } else {
                showNativeToast("Removed from saved");
            }
        } catch {
            setBookmarks(prev);
        }
    };

    const handleRevokeSession = async (id: string) => {
        setRevokingId(id);
        try {
            const res = await fetch(`/api/user/sessions?id=${encodeURIComponent(id)}`, {
                method: "DELETE",
            });
            if (res.ok) {
                setSessions((list) => list.filter((s) => s.id !== id));
                showNativeToast("Device signed out");
            } else {
                showNativeToast("Unable to revoke session");
            }
        } catch {
            showNativeToast("Network error revoking session");
        } finally {
            setRevokingId(null);
        }
    };

    const handleRevokeAllOthers = async () => {
        setRevokingAll(true);
        try {
            const res = await fetch("/api/user/sessions?allOthers=1", {
                method: "DELETE",
            });
            const data = (await res.json()) as { revokedCount?: number };
            if (res.ok) {
                setSessions((list) => list.filter((s) => s.isCurrent));
                showNativeToast(`Signed out ${data.revokedCount ?? 0} other device(s)`);
            }
        } catch {
            showNativeToast("Network error signing out devices");
        } finally {
            setRevokingAll(false);
        }
    };

    const filteredContributions = contributions.filter(
        (c) => contribFilter === "ALL" || c.status === contribFilter
    );

    const tabs: Array<{ id: TabKey; label: string; icon: React.ReactNode; badge?: number }> = [
        {
            id: "overview",
            label: "Overview & Saved",
            icon: <Bookmark className="w-4 h-4" />,
            badge: bookmarks.length,
        },
        { id: "edit", label: "Edit Profile", icon: <Edit3 className="w-4 h-4" /> },
        {
            id: "contributions",
            label: "My Contributions",
            icon: <FileText className="w-4 h-4" />,
            badge: contributions.length,
        },
        {
            id: "security",
            label: "Security & Devices",
            icon: <ShieldCheck className="w-4 h-4" />,
            badge: sessions.length,
        },
        { id: "preferences", label: "Preferences & Labs", icon: <Settings className="w-4 h-4" /> },
    ];

    const initials = profile.name
        .split(/\s+/)
        .filter(Boolean)
        .slice(0, 2)
        .map((p) => p[0]?.toUpperCase())
        .join("");

    const badgeIcon = (icon: string) => {
        switch (icon) {
            case "shield":
                return <ShieldCheck className="w-4 h-4" />;
            case "pin":
                return <MapPin className="w-4 h-4" />;
            case "star":
                return <Star className="w-4 h-4" />;
            case "camera":
                return <Camera className="w-4 h-4" />;
            default:
                return <Award className="w-4 h-4" />;
        }
    };

    return (
        <div className="max-w-5xl mx-auto space-y-6">
            {/* Style 1 Identity Hero */}
            <section className="rounded-2xl border border-border bg-card shadow-sm overflow-hidden">
                <div className="bg-[#1E1915] text-[#FBF7EF] px-5 py-6 sm:px-7 sm:py-7 relative overflow-hidden">
                    <div
                        className="airmail-stripe absolute top-0 inset-x-0 h-1.5 opacity-95"
                        aria-hidden="true"
                    />
                    <div className="flex flex-col md:flex-row md:items-center justify-between gap-5 relative z-10">
                        <div className="flex items-start sm:items-center gap-4">
                            <div className="h-16 w-16 sm:h-20 sm:w-20 rounded-2xl bg-gradient-to-br from-[#B4161B] to-[#7D0F13] text-white flex items-center justify-center font-heading text-2xl sm:text-3xl font-extrabold shadow-md ring-2 ring-white/15 shrink-0 overflow-hidden">
                                {profile.avatarUrl ? (
                                    // eslint-disable-next-line @next/next/no-img-element
                                    <img
                                        src={profile.avatarUrl}
                                        alt={profile.name}
                                        className="h-full w-full object-cover"
                                    />
                                ) : (
                                    initials || <User className="h-8 w-8" />
                                )}
                            </div>
                            <div className="min-w-0">
                                <div className="flex flex-wrap items-center gap-2">
                                    <h1 className="font-heading text-2xl sm:text-3xl font-extrabold tracking-tight text-white truncate">
                                        {profile.name}
                                    </h1>
                                    <span
                                        className={cn(
                                            "inline-flex items-center rounded-full border px-2.5 py-0.5 font-mono text-[10px] font-bold uppercase tracking-wider",
                                            roleBadgeStyle(profile.role)
                                        )}
                                    >
                                        {profile.role.replace("_", " ")}
                                    </span>
                                    {profile.twoFactorEnabled && (
                                        <span className="inline-flex items-center gap-1 rounded-full bg-emerald-500/20 border border-emerald-400/30 px-2 py-0.5 text-[10px] font-bold text-emerald-300">
                                            <ShieldCheck className="w-3 h-3" />
                                            2FA Active
                                        </span>
                                    )}
                                </div>
                                <p className="text-sm text-[#D6CBBC] mt-0.5 truncate">
                                    {profile.email}
                                </p>
                                {profile.bio && (
                                    <p className="text-xs sm:text-sm text-[#BFB3A2] mt-2 max-w-xl leading-relaxed">
                                        {profile.bio}
                                    </p>
                                )}
                                <div className="mt-3 flex flex-wrap items-center gap-3 text-xs text-[#CFC4B4]">
                                    {profile.district && (
                                        <span className="inline-flex items-center gap-1">
                                            <MapPin className="w-3.5 h-3.5 text-[#F5B700]" />
                                            {profile.district} District
                                        </span>
                                    )}
                                    {profile.homePostOffice && (
                                        <Link
                                            href={`/office/${profile.homePostOffice.slug}`}
                                            className="inline-flex items-center gap-1 hover:text-white underline decoration-white/30 underline-offset-4"
                                        >
                                            <Building2 className="w-3.5 h-3.5 text-[#F5B700]" />
                                            Home PO: {profile.homePostOffice.name} (
                                            {profile.homePostOffice.postalCode})
                                        </Link>
                                    )}
                                </div>
                            </div>
                        </div>

                        {/* Reputation Tier Pill */}
                        <div className="rounded-xl border border-white/10 bg-white/[0.05] px-4 py-3.5 min-w-[210px] shrink-0">
                            <div className="flex items-center justify-between gap-2">
                                <span className="font-mono text-[10px] uppercase tracking-wider text-[#F5B700] font-bold">
                                    Level {initialReputation.level} · Tier
                                </span>
                                <span className="font-mono text-xs font-bold text-white">
                                    {initialReputation.xp} XP
                                </span>
                            </div>
                            <p className="font-heading text-lg font-extrabold text-white mt-0.5">
                                {initialReputation.tier}
                            </p>
                            <div className="mt-2 h-1.5 w-full rounded-full bg-white/15 overflow-hidden">
                                <div
                                    className="h-full rounded-full bg-[#F5B700]"
                                    style={{ width: `${initialReputation.progressPct}%` }}
                                />
                            </div>
                            <p className="mt-1.5 text-[11px] text-[#BFB3A2]">
                                {initialReputation.approvalRate}% approval rate ·{" "}
                                {initialStats.approvedEdits} approved edits
                            </p>
                        </div>
                    </div>

                    {/* Quick Staff Desk & Sign-Out Strip inside Profile Hero */}
                    <div className="mt-4 pt-3.5 border-t border-white/10 flex flex-wrap items-center gap-2">
                        {isStaff && (
                            <Link
                                href="/dashboard"
                                className="inline-flex h-10 flex-1 sm:flex-none items-center justify-center gap-2 rounded-xl bg-[#F5B700] px-4 text-xs sm:text-sm font-extrabold text-[#1E1915] hover:bg-[#e3aa00] transition-colors"
                            >
                                <ShieldCheck className="w-4 h-4 shrink-0" />
                                <span>Open Mission Control</span>
                            </Link>
                        )}
                        <button
                            type="button"
                            onClick={() => signOut({ callbackUrl: "/" })}
                            className="inline-flex h-10 items-center justify-center gap-1.5 rounded-xl border border-white/15 bg-white/[0.06] px-3.5 text-xs font-bold text-[#F5EFE6] hover:bg-white/15 transition-colors"
                        >
                            <LogOut className="w-3.5 h-3.5 shrink-0" />
                            <span>Sign Out</span>
                        </button>
                    </div>
                </div>

                {/* Navigation Tabs Bar */}
                <div className="flex items-center gap-1 overflow-x-auto px-3 sm:px-5 py-2 bg-muted/40 border-t border-border">
                    {tabs.map((tab) => {
                        const active = activeTab === tab.id;
                        return (
                            <button
                                key={tab.id}
                                type="button"
                                onClick={() => setActiveTab(tab.id)}
                                className={cn(
                                    "inline-flex items-center gap-2 rounded-xl px-3.5 py-2 text-xs sm:text-sm font-semibold whitespace-nowrap transition-all",
                                    active
                                        ? "bg-card text-foreground shadow-sm border border-border"
                                        : "text-muted-foreground hover:text-foreground hover:bg-card/50"
                                )}
                            >
                                <span className={cn(active && "text-primary")}>{tab.icon}</span>
                                <span>{tab.label}</span>
                                {typeof tab.badge === "number" && tab.badge > 0 && (
                                    <span className="rounded-full bg-muted px-1.5 py-0.5 font-mono text-[10px] font-bold text-foreground">
                                        {tab.badge}
                                    </span>
                                )}
                            </button>
                        );
                    })}
                </div>
            </section>

            {/* TAB 1: OVERVIEW & SAVED */}
            {activeTab === "overview" && (
                <div className="space-y-6">
                    {/* Quick Stats */}
                    <div className="grid grid-cols-2 lg:grid-cols-4 gap-3.5">
                        <div className="rounded-xl border border-border bg-card p-4 shadow-sm">
                            <p className="text-xs font-semibold text-muted-foreground">Saved Locations</p>
                            <p className="font-heading text-2xl font-extrabold text-foreground mt-1">
                                {bookmarks.length}
                            </p>
                            <p className="text-[11px] text-muted-foreground mt-0.5">
                                Synced Web &amp; Android
                            </p>
                        </div>
                        <div className="rounded-xl border border-border bg-card p-4 shadow-sm">
                            <p className="text-xs font-semibold text-muted-foreground">
                                Approved Updates
                            </p>
                            <p className="font-heading text-2xl font-extrabold text-emerald-700 dark:text-emerald-400 mt-1">
                                {initialStats.approvedEdits}
                            </p>
                            <p className="text-[11px] text-muted-foreground mt-0.5">
                                {initialStats.pendingEdits} pending review
                            </p>
                        </div>
                        <div className="rounded-xl border border-border bg-card p-4 shadow-sm">
                            <p className="text-xs font-semibold text-muted-foreground">
                                Active Devices
                            </p>
                            <p className="font-heading text-2xl font-extrabold text-foreground mt-1">
                                {sessions.length}
                            </p>
                            <button
                                type="button"
                                onClick={() => setActiveTab("security")}
                                className="text-[11px] font-semibold text-primary hover:underline mt-0.5"
                            >
                                Manage sessions &rarr;
                            </button>
                        </div>
                        <button
                            type="button"
                            onClick={() => setActiveTab("security")}
                            className="rounded-xl border border-border bg-card p-4 shadow-sm text-left hover:border-primary/40 transition-colors"
                        >
                            <p className="text-xs font-semibold text-muted-foreground">
                                Account Security
                            </p>
                            <p className="font-heading text-lg font-extrabold mt-1.5 flex items-center gap-1.5">
                                {profile.twoFactorEnabled ? (
                                    <span className="text-emerald-700 dark:text-emerald-400 inline-flex items-center gap-1">
                                        <ShieldCheck className="w-4 h-4" /> Protected
                                    </span>
                                ) : (
                                    <span className="text-amber-700 dark:text-amber-400 inline-flex items-center gap-1">
                                        <ShieldAlert className="w-4 h-4" /> Enable 2FA
                                    </span>
                                )}
                            </p>
                            <p className="text-[11px] text-muted-foreground mt-0.5">
                                Last sign-in {formatRelativeDate(profile.lastLoginAt)}
                            </p>
                        </button>
                    </div>

                    {/* Saved Post Offices & Villages */}
                    <div className="rounded-2xl border border-border bg-card shadow-sm overflow-hidden">
                        <div className="px-5 py-4 border-b border-border flex flex-wrap items-center justify-between gap-3">
                            <div>
                                <h2 className="font-heading text-lg font-extrabold">
                                    Saved Post Offices &amp; Villages
                                </h2>
                                <p className="text-xs text-muted-foreground">
                                    Synced automatically across your browser and the Lanka Post Android app.
                                </p>
                            </div>
                            <Button asChild variant="outline" size="sm" className="rounded-xl">
                                <Link href="/browse">Explore Directory</Link>
                            </Button>
                        </div>

                        {bookmarks.length === 0 ? (
                            <div className="p-8 text-center space-y-2">
                                <Bookmark className="w-8 h-8 text-muted-foreground/50 mx-auto" />
                                <p className="text-sm font-semibold text-foreground">
                                    No saved locations yet
                                </p>
                                <p className="text-xs text-muted-foreground max-w-sm mx-auto">
                                    Tap the Save button on any post office or Sri Lanka village page
                                    to pin it here for instant access.
                                </p>
                            </div>
                        ) : (
                            <div className="divide-y divide-border">
                                {bookmarks.map((b) => {
                                    const href =
                                        b.targetType === "PLACE"
                                            ? `/place/${b.targetSlug}`
                                            : `/office/${b.targetSlug}`;
                                    return (
                                        <div
                                            key={b.id}
                                            className="px-5 py-3.5 flex items-center justify-between gap-3 hover:bg-muted/30 transition-colors"
                                        >
                                            <div className="flex items-center gap-3 min-w-0">
                                                <span
                                                    className={cn(
                                                        "h-9 w-9 rounded-xl flex items-center justify-center shrink-0",
                                                        b.targetType === "PLACE"
                                                            ? "bg-[#F5B700]/20 text-[#7A5400] dark:text-[#F5B700]"
                                                            : "bg-primary/10 text-primary"
                                                    )}
                                                >
                                                    {b.targetType === "PLACE" ? (
                                                        <MapPin className="w-4 h-4" />
                                                    ) : (
                                                        <Building2 className="w-4 h-4" />
                                                    )}
                                                </span>
                                                <div className="min-w-0">
                                                    <Link
                                                        href={href}
                                                        className="text-sm font-bold text-foreground hover:text-primary truncate block"
                                                    >
                                                        {b.label}
                                                    </Link>
                                                    <p className="text-xs text-muted-foreground truncate">
                                                        {b.targetType === "PLACE"
                                                            ? "Village / Place"
                                                            : "Post Office"}
                                                        {b.subtitle ? ` · ${b.subtitle}` : ""}
                                                    </p>
                                                </div>
                                            </div>
                                            <div className="flex items-center gap-2 shrink-0">
                                                {b.postalCode && (
                                                    <button
                                                        type="button"
                                                        onClick={() => {
                                                            void navigator.clipboard?.writeText(
                                                                b.postalCode!
                                                            );
                                                            showNativeToast(
                                                                `Copied ${b.postalCode}`
                                                            );
                                                        }}
                                                        className="inline-flex items-center gap-1.5 rounded-lg border border-dashed border-border bg-muted/50 px-2.5 py-1 font-mono text-xs font-bold hover:border-foreground"
                                                        title="Copy postal code"
                                                    >
                                                        <span>{b.postalCode}</span>
                                                        <Copy className="w-3 h-3 text-muted-foreground" />
                                                    </button>
                                                )}
                                                <button
                                                    type="button"
                                                    onClick={() => void handleRemoveBookmark(b.id)}
                                                    className="p-2 rounded-lg text-muted-foreground hover:text-destructive hover:bg-destructive/10 transition-colors"
                                                    aria-label={`Remove ${b.label}`}
                                                >
                                                    <Trash2 className="w-4 h-4" />
                                                </button>
                                            </div>
                                        </div>
                                    );
                                })}
                            </div>
                        )}
                    </div>

                    {/* Contributor Badges */}
                    <div className="rounded-2xl border border-border bg-card shadow-sm p-5">
                        <div className="flex items-center justify-between mb-4">
                            <div>
                                <h2 className="font-heading text-lg font-extrabold">
                                    Contributor Badges
                                </h2>
                                <p className="text-xs text-muted-foreground">
                                    Earned automatically as you help keep Sri Lanka&apos;s postal directory accurate.
                                </p>
                            </div>
                        </div>
                        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
                            {initialReputation.badges.map((badge) => (
                                <div
                                    key={badge.id}
                                    className={cn(
                                        "rounded-xl border p-3.5 flex items-start gap-3 transition-colors",
                                        badge.earned
                                            ? "border-emerald-600/30 bg-emerald-500/[0.06]"
                                            : "border-border bg-muted/30 opacity-65"
                                    )}
                                >
                                    <span
                                        className={cn(
                                            "h-9 w-9 rounded-xl flex items-center justify-center shrink-0",
                                            badge.earned
                                                ? "bg-emerald-600 text-white"
                                                : "bg-muted text-muted-foreground"
                                        )}
                                    >
                                        {badgeIcon(badge.icon)}
                                    </span>
                                    <div className="min-w-0">
                                        <p className="text-sm font-bold text-foreground flex items-center gap-1.5">
                                            <span>{badge.label}</span>
                                            {badge.earned && (
                                                <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600" />
                                            )}
                                        </p>
                                        <p className="text-xs text-muted-foreground mt-0.5 leading-snug">
                                            {badge.description}
                                        </p>
                                    </div>
                                </div>
                            ))}
                        </div>
                    </div>
                </div>
            )}

            {/* TAB 2: EDIT PROFILE */}
            {activeTab === "edit" && (
                <form
                    onSubmit={handleSaveProfile}
                    className="rounded-2xl border border-border bg-card shadow-sm"
                >
                    <div className="px-5 py-4 border-b border-border bg-muted/30 rounded-t-2xl">
                        <h2 className="font-heading text-lg font-extrabold">Profile Details</h2>
                        <p className="text-xs text-muted-foreground">
                            Update your display identity, district, and Home / Duty Post Office.
                        </p>
                    </div>
                    <div className="p-5 sm:p-6 space-y-5">
                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                            <div>
                                <label
                                    htmlFor="profile-name"
                                    className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1.5"
                                >
                                    Full Name
                                </label>
                                <Input
                                    id="profile-name"
                                    value={name}
                                    onChange={(e) => setName(e.target.value)}
                                    className="h-11 rounded-xl bg-background"
                                    required
                                    minLength={2}
                                    maxLength={60}
                                />
                            </div>
                            <div>
                                <label
                                    htmlFor="profile-phone"
                                    className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1.5"
                                >
                                    Contact Phone (Optional)
                                </label>
                                <div className="relative">
                                    <Phone className="w-4 h-4 text-muted-foreground absolute left-3.5 top-3.5" />
                                    <Input
                                        id="profile-phone"
                                        value={phone}
                                        onChange={(e) => setPhone(e.target.value)}
                                        placeholder="077 123 4567"
                                        className="pl-10 h-11 rounded-xl bg-background"
                                        maxLength={24}
                                    />
                                </div>
                            </div>
                        </div>

                        <div>
                            <label
                                htmlFor="profile-bio"
                                className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1.5"
                            >
                                Short Bio
                            </label>
                            <textarea
                                id="profile-bio"
                                rows={3}
                                maxLength={280}
                                value={bio}
                                onChange={(e) => setBio(e.target.value)}
                                placeholder="Postal enthusiast, local contributor, or station staff..."
                                className="w-full rounded-xl border border-input bg-background px-3.5 py-2.5 text-base sm:text-sm focus:outline-none focus:ring-2 focus:ring-primary/25"
                            />
                            <p className="text-[11px] text-muted-foreground text-right mt-1">
                                {bio.length}/280
                            </p>
                        </div>

                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                            <div>
                                <label
                                    htmlFor="profile-district"
                                    className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1.5"
                                >
                                    Home District
                                </label>
                                <select
                                    id="profile-district"
                                    value={district}
                                    onChange={(e) => setDistrict(e.target.value)}
                                    className="w-full h-11 rounded-xl border border-input bg-background px-3 text-base sm:text-sm focus:outline-none focus:ring-2 focus:ring-primary/25"
                                >
                                    <option value="">Select district...</option>
                                    {SRI_LANKA_DISTRICTS.map((d) => (
                                        <option key={d} value={d}>
                                            {d}
                                        </option>
                                    ))}
                                </select>
                            </div>

                            <div>
                                <label
                                    htmlFor="profile-home-po"
                                    className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1.5"
                                >
                                    Home / Duty Post Office
                                </label>
                                {selectedOffice ? (
                                    <div className="h-11 rounded-xl border border-primary/30 bg-primary/5 px-3 flex items-center justify-between gap-2">
                                        <div className="min-w-0 truncate text-sm font-semibold">
                                            {selectedOffice.name}{" "}
                                            <span className="font-mono text-xs text-muted-foreground">
                                                ({selectedOffice.postalCode})
                                            </span>
                                        </div>
                                        <button
                                            type="button"
                                            onClick={() => setSelectedOffice(null)}
                                            className="p-1 rounded-md hover:bg-muted text-muted-foreground"
                                            aria-label="Clear home post office"
                                        >
                                            <X className="w-4 h-4" />
                                        </button>
                                    </div>
                                ) : (
                                    <div className="relative">
                                        <Search className="w-4 h-4 text-muted-foreground absolute left-3.5 top-3.5" />
                                        <Input
                                            id="profile-home-po"
                                            value={officeQuery}
                                            onChange={(e) => setOfficeQuery(e.target.value)}
                                            placeholder="Search post office or postcode..."
                                            className="pl-10 h-11 rounded-xl bg-background"
                                        />
                                        {(officeResults.length > 0 || searchingOffice) && (
                                            <div className="absolute z-20 mt-1 w-full rounded-xl border border-border bg-card shadow-lg overflow-hidden">
                                                {searchingOffice ? (
                                                    <div className="p-3 text-xs text-muted-foreground flex items-center gap-2">
                                                        <Loader2 className="w-3.5 h-3.5 animate-spin" />
                                                        Searching offices...
                                                    </div>
                                                ) : (
                                                    officeResults.map((o) => (
                                                        <button
                                                            key={o.id}
                                                            type="button"
                                                            onClick={() => {
                                                                setSelectedOffice(o);
                                                                setOfficeQuery("");
                                                                setOfficeResults([]);
                                                            }}
                                                            className="w-full px-3.5 py-2.5 text-left text-sm hover:bg-muted flex items-center justify-between"
                                                        >
                                                            <span className="font-semibold truncate">
                                                                {o.name}
                                                            </span>
                                                            <span className="font-mono text-xs text-muted-foreground shrink-0 ml-2">
                                                                {o.postalCode}
                                                            </span>
                                                        </button>
                                                    ))
                                                )}
                                            </div>
                                        )}
                                    </div>
                                )}
                            </div>
                        </div>

                        <div className="pt-2 flex justify-end">
                            <Button
                                type="submit"
                                disabled={savingProfile}
                                className="h-11 px-6 rounded-xl font-bold"
                            >
                                {savingProfile ? (
                                    <Loader2 className="w-4 h-4 mr-2 animate-spin" />
                                ) : (
                                    <Save className="w-4 h-4 mr-2" />
                                )}
                                Save Profile Changes
                            </Button>
                        </div>
                    </div>
                </form>
            )}

            {/* TAB 3: MY CONTRIBUTIONS */}
            {activeTab === "contributions" && (
                <div className="rounded-2xl border border-border bg-card shadow-sm overflow-hidden">
                    <div className="px-5 py-4 border-b border-border flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                        <div>
                            <h2 className="font-heading text-lg font-extrabold">
                                My Directory Contributions
                            </h2>
                            <p className="text-xs text-muted-foreground">
                                Track moderation status and reviewer feedback on your submitted edits.
                            </p>
                        </div>
                        <div className="flex flex-wrap items-center gap-1.5">
                            {["ALL", "PENDING", "MORE_INFO", "APPROVED", "REJECTED"].map((st) => (
                                <button
                                    key={st}
                                    type="button"
                                    onClick={() => setContribFilter(st)}
                                    className={cn(
                                        "rounded-lg px-2.5 py-1 text-xs font-semibold transition-colors",
                                        contribFilter === st
                                            ? "bg-primary text-primary-foreground"
                                            : "bg-muted text-muted-foreground hover:text-foreground"
                                    )}
                                >
                                    {st === "ALL" ? "All" : st.replace("_", " ")}
                                </button>
                            ))}
                        </div>
                    </div>

                    {filteredContributions.length === 0 ? (
                        <div className="p-10 text-center space-y-3">
                            <FileText className="w-8 h-8 text-muted-foreground/50 mx-auto" />
                            <p className="text-sm font-semibold">No contributions match this filter</p>
                            <Button asChild size="sm" className="rounded-xl font-bold">
                                <Link href="/suggest">Submit a Post Office Update</Link>
                            </Button>
                        </div>
                    ) : (
                        <div className="divide-y divide-border">
                            {filteredContributions.map((item) => {
                                let parsedName = item.postOffice?.name || "New Post Office";
                                try {
                                    const parsed = JSON.parse(item.changes || "{}") as {
                                        name?: string;
                                    };
                                    if (!item.postOffice && parsed.name) parsedName = parsed.name;
                                } catch {
                                    // ignore
                                }
                                return (
                                    <div key={item.id} className="p-4 sm:px-5 space-y-2">
                                        <div className="flex flex-wrap items-center justify-between gap-2">
                                            <div className="flex items-center gap-2 min-w-0">
                                                <span className="rounded-md bg-muted px-2 py-0.5 font-mono text-[10px] font-bold uppercase">
                                                    {item.type}
                                                </span>
                                                {item.postOffice ? (
                                                    <Link
                                                        href={`/office/${item.postOffice.slug}`}
                                                        className="font-bold text-sm hover:text-primary truncate"
                                                    >
                                                        {parsedName} ({item.postOffice.postalCode})
                                                    </Link>
                                                ) : (
                                                    <span className="font-bold text-sm truncate">
                                                        {parsedName}
                                                    </span>
                                                )}
                                            </div>
                                            <span
                                                className={cn(
                                                    "inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-[11px] font-bold",
                                                    item.status === "APPROVED" &&
                                                        "bg-emerald-500/15 text-emerald-700 dark:text-emerald-400",
                                                    item.status === "REJECTED" &&
                                                        "bg-destructive/15 text-destructive",
                                                    item.status === "PENDING" &&
                                                        "bg-amber-500/15 text-amber-800 dark:text-amber-300",
                                                    item.status === "MORE_INFO" &&
                                                        "bg-blue-500/15 text-blue-700 dark:text-blue-300"
                                                )}
                                            >
                                                {item.status === "APPROVED" && (
                                                    <CheckCircle2 className="w-3 h-3" />
                                                )}
                                                {item.status === "REJECTED" && (
                                                    <XCircle className="w-3 h-3" />
                                                )}
                                                {(item.status === "PENDING" ||
                                                    item.status === "MORE_INFO") && (
                                                    <Clock className="w-3 h-3" />
                                                )}
                                                <span>{item.status.replace("_", " ")}</span>
                                            </span>
                                        </div>
                                        {item.reason && (
                                            <p className="text-xs text-muted-foreground">
                                                Note: {item.reason}
                                            </p>
                                        )}
                                        {item.moderatorNote && (
                                            <div className="rounded-lg bg-muted/60 border border-border px-3 py-2 text-xs">
                                                <span className="font-bold text-foreground">
                                                    Moderator Feedback:{" "}
                                                </span>
                                                <span className="text-muted-foreground">
                                                    {item.moderatorNote}
                                                </span>
                                            </div>
                                        )}
                                        <p className="text-[11px] font-mono text-muted-foreground">
                                            Submitted {new Date(item.createdAt).toLocaleDateString()}
                                        </p>
                                    </div>
                                );
                            })}
                        </div>
                    )}
                </div>
            )}

            {/* TAB 4: SECURITY & ACTIVE DEVICES */}
            {activeTab === "security" && (
                <div className="space-y-6">
                    {/* Active Devices Manager */}
                    <div className="rounded-2xl border border-border bg-card shadow-sm overflow-hidden">
                        <div className="px-5 py-4 border-b border-border flex flex-col sm:flex-row sm:items-center justify-between gap-3 bg-muted/30">
                            <div>
                                <h2 className="font-heading text-lg font-extrabold">
                                    Active Devices &amp; Sessions
                                </h2>
                                <p className="text-xs text-muted-foreground">
                                    Monitor signed-in browsers and Android devices. Revoke any unrecognized session instantly.
                                </p>
                            </div>
                            {sessions.filter((s) => !s.isCurrent).length > 0 && (
                                <Button
                                    type="button"
                                    variant="outline"
                                    size="sm"
                                    disabled={revokingAll}
                                    onClick={() => void handleRevokeAllOthers()}
                                    className="rounded-xl text-destructive border-destructive/30 hover:bg-destructive/10"
                                >
                                    {revokingAll ? (
                                        <Loader2 className="w-3.5 h-3.5 mr-1.5 animate-spin" />
                                    ) : (
                                        <LogOut className="w-3.5 h-3.5 mr-1.5" />
                                    )}
                                    Sign out other devices
                                </Button>
                            )}
                        </div>
                        {sessions.length === 0 ? (
                            <div className="p-6 text-sm text-muted-foreground">
                                No active tracked sessions found. Your next sign-in will appear here.
                            </div>
                        ) : (
                            <div className="divide-y divide-border">
                                {sessions.map((s) => (
                                    <div
                                        key={s.id}
                                        className="px-5 py-3.5 flex items-center justify-between gap-3"
                                    >
                                        <div className="flex items-center gap-3 min-w-0">
                                            <span
                                                className={cn(
                                                    "h-10 w-10 rounded-xl flex items-center justify-center shrink-0",
                                                    s.platform === "ANDROID"
                                                        ? "bg-emerald-500/15 text-emerald-700 dark:text-emerald-400"
                                                        : "bg-muted text-foreground"
                                                )}
                                            >
                                                {s.platform === "ANDROID" ? (
                                                    <Smartphone className="w-5 h-5" />
                                                ) : (
                                                    <Laptop className="w-5 h-5" />
                                                )}
                                            </span>
                                            <div className="min-w-0">
                                                <div className="flex items-center gap-2 flex-wrap">
                                                    <p className="text-sm font-bold text-foreground truncate">
                                                        {s.deviceName}
                                                    </p>
                                                    {s.isCurrent && (
                                                        <span className="rounded-full bg-emerald-500/15 border border-emerald-600/30 px-2 py-0.5 text-[10px] font-bold text-emerald-700 dark:text-emerald-400">
                                                            This Device
                                                        </span>
                                                    )}
                                                </div>
                                                <p className="text-xs text-muted-foreground font-mono">
                                                    {s.platform} · Active{" "}
                                                    {formatRelativeDate(s.lastActiveAt)}
                                                    {s.ipAddress ? ` · ${s.ipAddress}` : ""}
                                                </p>
                                            </div>
                                        </div>
                                        {!s.isCurrent && (
                                            <Button
                                                type="button"
                                                variant="ghost"
                                                size="sm"
                                                disabled={revokingId === s.id}
                                                onClick={() => void handleRevokeSession(s.id)}
                                                className="rounded-xl text-xs font-semibold text-destructive hover:bg-destructive/10 shrink-0"
                                            >
                                                {revokingId === s.id ? (
                                                    <Loader2 className="w-3.5 h-3.5 animate-spin" />
                                                ) : (
                                                    "Revoke"
                                                )}
                                            </Button>
                                        )}
                                    </div>
                                ))}
                            </div>
                        )}
                    </div>

                    <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
                        <div className="rounded-2xl border border-border bg-card shadow-sm overflow-hidden">
                            <div className="px-5 py-4 border-b border-border bg-muted/30">
                                <h2 className="font-heading text-lg font-extrabold">
                                    Change Password
                                </h2>
                                <p className="text-xs text-muted-foreground">
                                    Updating your password automatically signs out all other devices.
                                </p>
                            </div>
                            <div className="p-5">
                                <ChangePasswordForm />
                            </div>
                        </div>

                        <div className="rounded-2xl border border-border bg-card shadow-sm overflow-hidden">
                            <div className="px-5 py-4 border-b border-border bg-muted/30">
                                <h2 className="font-heading text-lg font-extrabold">
                                    Two-Factor Authentication
                                </h2>
                                <p className="text-xs text-muted-foreground">
                                    Protect both Web and Android logins with an authenticator app.
                                </p>
                            </div>
                            <div className="p-5">
                                <TwoFactorAuthManager
                                    enabled={profile.twoFactorEnabled}
                                    backupCodeCount={profile.backupCodeCount}
                                />
                            </div>
                        </div>
                    </div>
                </div>
            )}

            {/* TAB 5: PREFERENCES & BETA LABS */}
            {activeTab === "preferences" && (
                <div className="space-y-6">
                    <div className="rounded-2xl border border-border bg-card shadow-sm overflow-hidden">
                        <div className="px-5 py-4 border-b border-border bg-muted/30 flex items-center gap-2">
                            <Globe className="w-5 h-5 text-primary" />
                            <div>
                                <h2 className="font-heading text-lg font-extrabold">
                                    Regional Preferences
                                </h2>
                                <p className="text-xs text-muted-foreground">
                                    Synced default language and postage calculator currency.
                                </p>
                            </div>
                        </div>
                        <div className="p-5 sm:p-6 space-y-4">
                            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                                <div>
                                    <label
                                        htmlFor="pref-locale"
                                        className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1.5"
                                    >
                                        Preferred Language
                                    </label>
                                    <select
                                        id="pref-locale"
                                        value={preferredLocale}
                                        onChange={(e) => setPreferredLocale(e.target.value)}
                                        className="w-full h-11 rounded-xl border border-input bg-background px-3 text-sm"
                                    >
                                        <option value="en">English</option>
                                        <option value="si">සිංහල (Sinhala)</option>
                                        <option value="ta">தமிழ் (Tamil)</option>
                                    </select>
                                </div>
                                <div>
                                    <label
                                        htmlFor="pref-currency"
                                        className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1.5"
                                    >
                                        Postage Calculator Currency
                                    </label>
                                    <select
                                        id="pref-currency"
                                        value={preferredCurrency}
                                        onChange={(e) => setPreferredCurrency(e.target.value)}
                                        className="w-full h-11 rounded-xl border border-input bg-background px-3 text-sm"
                                    >
                                        <option value="LKR">LKR (Sri Lankan Rupee)</option>
                                        <option value="USD">USD (US Dollar)</option>
                                    </select>
                                </div>
                            </div>
                            <div className="flex justify-end">
                                <Button
                                    type="button"
                                    onClick={() => void handleSavePreferences()}
                                    disabled={savingPrefs}
                                    className="h-10 px-5 rounded-xl font-bold"
                                >
                                    {savingPrefs ? (
                                        <Loader2 className="w-4 h-4 mr-2 animate-spin" />
                                    ) : (
                                        <Save className="w-4 h-4 mr-2" />
                                    )}
                                    Save Preferences
                                </Button>
                            </div>
                        </div>
                    </div>

                    <div className="rounded-2xl border border-border bg-card shadow-sm overflow-hidden">
                        <div className="px-5 py-4 border-b border-border bg-muted/30 flex items-center gap-2">
                            <Sparkles className="w-5 h-5 text-primary" />
                            <div>
                                <h2 className="font-heading text-lg font-extrabold">
                                    Opt-In Beta Labs
                                </h2>
                                <p className="text-xs text-muted-foreground">
                                    Enable experimental staff &amp; power-user features on your account.
                                </p>
                            </div>
                        </div>
                        <div className="p-5 sm:p-6">
                            <BetaFeaturesManager
                                initialEnabled={profile.mailRoutingBetaEnabled}
                                betaAvailable={profile.mailRoutingBetaAvailable}
                                selfOptInAllowed={profile.mailRoutingSelfOptIn}
                                role={profile.role}
                            />
                        </div>
                    </div>
                </div>
            )}
        </div>
    );
}
