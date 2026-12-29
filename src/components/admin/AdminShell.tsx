"use client";

import * as React from "react";
import { signOut } from "next-auth/react";
import {
    LayoutDashboard,
    Building2,
    MapPin,
    ShieldCheck,
    FileText,
    Menu,
    Search,
    Calculator,
    Code2,
    Users,
    Clock,
    UserCheck,
    Settings,
    ExternalLink,
    LogOut,
    PlusCircle,
    PanelLeftClose,
    PanelLeftOpen,
} from "lucide-react";
import { Link, usePathname } from "@/navigation";
import { StampMark } from "@/components/brand/StampLogo";
import { ThemeToggle } from "@/components/theme-toggle";
import { Sheet, SheetContent } from "@/components/shell/Sheet";
import { stripLocalePrefix } from "@/lib/locale";
import { triggerHaptic } from "@/lib/haptics";
import { cn } from "@/lib/utils";
import { useInstantLocale, type AppLocale } from "@/context/InstantLocaleContext";
import AdminCommandPalette from "./AdminCommandPalette";

interface AdminShellProps {
    user: {
        name: string;
        email: string;
        role: string;
    };
    queueBadge: number;
    children: React.ReactNode;
}

const ROLE_LABELS: Record<string, string> = {
    SUPER_ADMIN: "Super Admin",
    ADMIN: "Admin",
    MODERATOR: "Moderator",
    CONTRIBUTOR: "Contributor",
};

const ROUTE_TITLES: Array<{ match: (p: string) => boolean; title: string }> = [
    { match: (p) => p === "/dashboard", title: "Mission Control" },
    { match: (p) => p.startsWith("/dashboard/offices"), title: "Post Offices" },
    { match: (p) => p.startsWith("/dashboard/places"), title: "Villages & Places" },
    { match: (p) => p.startsWith("/dashboard/add"), title: "Add Post Office" },
    { match: (p) => p.startsWith("/dashboard/edit"), title: "Edit Post Office" },
    { match: (p) => p.startsWith("/dashboard/queue"), title: "Moderation Studio" },
    { match: (p) => p === "/dashboard/news/new", title: "New Dispatch" },
    { match: (p) => p.startsWith("/dashboard/news/"), title: "Edit Dispatch" },
    { match: (p) => p.startsWith("/dashboard/news"), title: "Newsroom" },
    { match: (p) => p.startsWith("/dashboard/rates"), title: "Postage Rates" },
    { match: (p) => p.startsWith("/dashboard/variables"), title: "Site Variables" },
    { match: (p) => p.startsWith("/dashboard/users"), title: "Users & Roles" },
    { match: (p) => p.startsWith("/dashboard/activity"), title: "Audit Log" },
    {
        match: (p) => p.startsWith("/dashboard/profile") || p.startsWith("/dashboard/settings"),
        title: "My Account & Security",
    },
    { match: (p) => p.startsWith("/dashboard/system"), title: "System & Backups" },
];

export default function AdminShell({ user, queueBadge, children }: AdminShellProps) {
    const pathname = stripLocalePrefix(usePathname() || "/dashboard");
    const [moreOpen, setMoreOpen] = React.useState(false);
    const [paletteOpen, setPaletteOpen] = React.useState(false);
    const [collapsed, setCollapsed] = React.useState(false);
    const { locale, setLocale } = useInstantLocale();

    const isModeratorPlus = ["SUPER_ADMIN", "ADMIN", "MODERATOR"].includes(user.role);
    const isAdminPlus = ["SUPER_ADMIN", "ADMIN"].includes(user.role);
    const isSuperAdmin = user.role === "SUPER_ADMIN";

    React.useEffect(() => {
        const onKeyDown = (e: KeyboardEvent) => {
            if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === "k") {
                e.preventDefault();
                setPaletteOpen((prev) => !prev);
            }
        };
        window.addEventListener("keydown", onKeyDown);
        return () => window.removeEventListener("keydown", onKeyDown);
    }, []);

    const currentTitle =
        ROUTE_TITLES.find((r) => r.match(pathname))?.title ||
        (isModeratorPlus ? "Control Desk" : "Contributor Hub");

    const desktopPrimaryLinks = isModeratorPlus
        ? [
              {
                  href: "/dashboard",
                  label: "Mission Control",
                  icon: LayoutDashboard,
                  active: pathname === "/dashboard",
              },
              {
                  href: "/dashboard/offices",
                  label: "Post Offices",
                  icon: Building2,
                  active:
                      pathname.startsWith("/dashboard/offices") ||
                      pathname.startsWith("/dashboard/add") ||
                      pathname.startsWith("/dashboard/edit"),
              },
              {
                  href: "/dashboard/places",
                  label: "Villages & Places",
                  icon: MapPin,
                  active: pathname.startsWith("/dashboard/places"),
              },
              {
                  href: "/dashboard/queue",
                  label: "Moderation Queue",
                  icon: ShieldCheck,
                  active: pathname.startsWith("/dashboard/queue"),
                  badge: queueBadge,
              },
              {
                  href: "/dashboard/news",
                  label: "Newsroom",
                  icon: FileText,
                  active: pathname.startsWith("/dashboard/news"),
              },
          ]
        : [
              {
                  href: "/dashboard",
                  label: "My Contributions",
                  icon: LayoutDashboard,
                  active: pathname === "/dashboard",
              },
              {
                  href: "/dashboard/offices",
                  label: "Search Directory",
                  icon: Building2,
                  active: pathname.startsWith("/dashboard/offices"),
              },
              {
                  href: "/dashboard/profile",
                  label: "Profile & Saved",
                  icon: UserCheck,
                  active: pathname.startsWith("/dashboard/profile"),
              },
          ];

    const secondaryLinks = isModeratorPlus
        ? [
              ...(isAdminPlus
                  ? [
                        {
                            href: "/dashboard/rates",
                            label: "Postage Rates",
                            icon: Calculator,
                            active: pathname.startsWith("/dashboard/rates"),
                        },
                        {
                            href: "/dashboard/variables",
                            label: "Site Variables",
                            icon: Code2,
                            active: pathname.startsWith("/dashboard/variables"),
                        },
                    ]
                  : []),
              ...(isSuperAdmin
                  ? [
                        {
                            href: "/dashboard/users",
                            label: "Users & Access",
                            icon: Users,
                            active: pathname.startsWith("/dashboard/users"),
                        },
                    ]
                  : []),
              {
                  href: "/dashboard/activity",
                  label: "Audit Log",
                  icon: Clock,
                  active: pathname.startsWith("/dashboard/activity"),
              },
              {
                  href: "/dashboard/profile",
                  label: "My Profile & Devices",
                  icon: UserCheck,
                  active: pathname.startsWith("/dashboard/profile"),
              },
              ...(isSuperAdmin
                  ? [
                        {
                            href: "/dashboard/system",
                            label: "System & Backups",
                            icon: Settings,
                            active: pathname.startsWith("/dashboard/system"),
                        },
                    ]
                  : []),
          ]
        : [];

    const mobileTabs = isModeratorPlus
        ? [
              { href: "/dashboard", label: "Desk", icon: LayoutDashboard, active: pathname === "/dashboard" },
              {
                  href: "/dashboard/offices",
                  label: "Offices",
                  icon: Building2,
                  active:
                      pathname.startsWith("/dashboard/offices") ||
                      pathname.startsWith("/dashboard/add") ||
                      pathname.startsWith("/dashboard/edit"),
              },
              {
                  href: "/dashboard/places",
                  label: "Places",
                  icon: MapPin,
                  active: pathname.startsWith("/dashboard/places"),
              },
              {
                  href: "/dashboard/queue",
                  label: "Queue",
                  icon: ShieldCheck,
                  active: pathname.startsWith("/dashboard/queue"),
                  badge: queueBadge,
              },
          ]
        : [
              { href: "/dashboard", label: "Edits", icon: LayoutDashboard, active: pathname === "/dashboard" },
              { href: "/dashboard/offices", label: "Offices", icon: Building2, active: pathname.startsWith("/dashboard/offices") },
              { href: "/dashboard/profile", label: "Account", icon: UserCheck, active: pathname.startsWith("/dashboard/profile") },
          ];

    const initials = user.name
        .split(/\s+/)
        .filter(Boolean)
        .slice(0, 2)
        .map((p) => p[0]?.toUpperCase())
        .join("");

    return (
        <div className="min-h-dvh bg-[#FBF7EF] dark:bg-[#14110E] text-foreground flex flex-col md:flex-row">
            {/* ===== Style 1: Deep Warm Espresso Left Control Rail ===== */}
            <aside
                className={cn(
                    "hidden md:flex shrink-0 flex-col bg-[#1E1915] text-[#FBF7EF] border-r border-[#332B24] sticky top-0 h-dvh transition-[width] duration-200",
                    collapsed ? "w-[74px]" : "w-64"
                )}
            >
                <div className="airmail-stripe h-1.5 shrink-0 opacity-95" aria-hidden="true" />

                {/* Brand & Collapse */}
                <div
                    className={cn(
                        "flex items-center gap-2 px-3.5 py-3.5 border-b border-white/10",
                        collapsed ? "justify-center" : "justify-between"
                    )}
                >
                    <Link href="/dashboard" className="flex items-center gap-2.5 min-w-0">
                        <StampMark size={34} />
                        {!collapsed && (
                            <div className="min-w-0">
                                <p className="font-heading text-sm font-extrabold tracking-tight text-white truncate">
                                    Lanka Post
                                </p>
                                <p className="font-mono text-[10px] uppercase tracking-widest text-[#F5B700]">
                                    Control Desk
                                </p>
                            </div>
                        )}
                    </Link>
                    {!collapsed && (
                        <button
                            type="button"
                            onClick={() => setCollapsed(true)}
                            aria-label="Collapse sidebar"
                            className="p-1.5 rounded-lg text-[#BFB3A2] hover:text-white hover:bg-white/10 transition-colors"
                        >
                            <PanelLeftClose className="w-4 h-4" />
                        </button>
                    )}
                </div>

                {/* Quick Command Search */}
                <div className="px-3 py-3 border-b border-white/10">
                    <button
                        type="button"
                        onClick={() => setPaletteOpen(true)}
                        title="Search offices, places, or tools (Ctrl/Cmd+K)"
                        className={cn(
                            "flex h-9 w-full items-center rounded-xl border border-white/12 bg-white/[0.06] text-xs text-[#CFC4B4] hover:bg-white/10 hover:text-white transition-colors",
                            collapsed ? "justify-center px-0" : "justify-between px-3"
                        )}
                    >
                        <span className="flex items-center gap-2 truncate">
                            <Search className="h-3.5 w-3.5 shrink-0 text-[#F5B700]" aria-hidden="true" />
                            {!collapsed && <span>Search desk...</span>}
                        </span>
                        {!collapsed && (
                            <kbd className="rounded bg-white/10 px-1.5 py-0.5 font-mono text-[10px] text-[#E5DBC9]">
                                ⌘K
                            </kbd>
                        )}
                    </button>
                </div>

                {/* Nav Sections */}
                <nav className="flex-1 overflow-y-auto px-2.5 py-4 space-y-5">
                    <div>
                        {!collapsed && (
                            <p className="px-2.5 mb-2 font-mono text-[10px] font-bold uppercase tracking-widest text-[#9C9082]">
                                Operations
                            </p>
                        )}
                        <ul className="space-y-1">
                            {desktopPrimaryLinks.map((item) => {
                                const Icon = item.icon;
                                return (
                                    <li key={item.href}>
                                        <Link
                                            href={item.href}
                                            title={collapsed ? item.label : undefined}
                                            className={cn(
                                                "flex min-h-[40px] items-center rounded-xl px-2.5 py-2 text-[13px] font-semibold transition-all",
                                                collapsed ? "justify-center" : "justify-between gap-2",
                                                item.active
                                                    ? "bg-[#B4161B] text-white shadow-sm"
                                                    : "text-[#D9CEBE] hover:bg-white/[0.07] hover:text-white"
                                            )}
                                        >
                                            <span className="flex items-center gap-2.5 truncate">
                                                <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                                                {!collapsed && <span className="truncate">{item.label}</span>}
                                            </span>
                                            {!collapsed && typeof item.badge === "number" && item.badge > 0 && (
                                                <span
                                                    className={cn(
                                                        "rounded-full px-1.5 py-0.5 font-mono text-[10px] font-extrabold leading-none",
                                                        item.active
                                                            ? "bg-[#F5B700] text-[#1E1915]"
                                                            : "bg-[#B4161B] text-white"
                                                    )}
                                                >
                                                    {item.badge > 99 ? "99+" : item.badge}
                                                </span>
                                            )}
                                        </Link>
                                    </li>
                                );
                            })}
                        </ul>
                    </div>

                    {secondaryLinks.length > 0 && (
                        <div>
                            {!collapsed && (
                                <p className="px-2.5 mb-2 font-mono text-[10px] font-bold uppercase tracking-widest text-[#9C9082]">
                                    System &amp; Access
                                </p>
                            )}
                            <ul className="space-y-1">
                                {secondaryLinks.map((item) => {
                                    const Icon = item.icon;
                                    return (
                                        <li key={item.href}>
                                            <Link
                                                href={item.href}
                                                title={collapsed ? item.label : undefined}
                                                className={cn(
                                                    "flex min-h-[38px] items-center gap-2.5 rounded-xl px-2.5 py-2 text-[13px] font-medium transition-colors",
                                                    collapsed && "justify-center",
                                                    item.active
                                                        ? "bg-white/14 text-white font-semibold"
                                                        : "text-[#C5B9A9] hover:bg-white/[0.06] hover:text-white"
                                                )}
                                            >
                                                <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                                                {!collapsed && <span className="truncate">{item.label}</span>}
                                            </Link>
                                        </li>
                                    );
                                })}
                            </ul>
                        </div>
                    )}

                    {isAdminPlus && (
                        <div className="pt-1">
                            <Link
                                href="/dashboard/add"
                                title={collapsed ? "Add Post Office" : undefined}
                                className={cn(
                                    "flex min-h-[40px] w-full items-center justify-center gap-2 rounded-xl bg-[#F5B700] px-3 py-2 text-xs font-extrabold text-[#1E1915] hover:bg-[#F5B700]/90 transition-colors shadow-sm",
                                    collapsed && "px-0"
                                )}
                            >
                                <PlusCircle className="h-4 w-4 shrink-0" aria-hidden="true" />
                                {!collapsed && <span>Add Post Office</span>}
                            </Link>
                        </div>
                    )}
                </nav>

                {/* Rail Footer */}
                <div className="border-t border-white/10 p-3 space-y-2.5 bg-[#191511]">
                    {collapsed ? (
                        <button
                            type="button"
                            onClick={() => setCollapsed(false)}
                            aria-label="Expand sidebar"
                            className="w-full h-9 rounded-xl flex items-center justify-center text-[#CFC4B4] hover:text-white hover:bg-white/10"
                        >
                            <PanelLeftOpen className="w-4 h-4" />
                        </button>
                    ) : (
                        <>
                            <div className="flex items-center justify-between gap-2 px-1">
                                <Link
                                    href="/dashboard/profile"
                                    className="flex items-center gap-2.5 min-w-0 hover:opacity-90"
                                >
                                    <span className="h-8 w-8 rounded-lg bg-[#B4161B] text-white font-heading text-xs font-extrabold flex items-center justify-center shrink-0">
                                        {initials || "U"}
                                    </span>
                                    <div className="min-w-0">
                                        <p className="text-xs font-bold text-white truncate">
                                            {user.name}
                                        </p>
                                        <p className="font-mono text-[10px] uppercase tracking-wider text-[#F5B700]">
                                            {ROLE_LABELS[user.role] || user.role}
                                        </p>
                                    </div>
                                </Link>
                                <button
                                    type="button"
                                    onClick={() => signOut({ callbackUrl: "/" })}
                                    title="Sign Out"
                                    aria-label="Sign Out"
                                    className="inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-lg text-[#BFB3A2] hover:bg-white/10 hover:text-red-300 transition-colors"
                                >
                                    <LogOut className="h-4 w-4" aria-hidden="true" />
                                </button>
                            </div>
                            <div className="flex items-center gap-1.5">
                                <Link
                                    href="/"
                                    className="flex-1 flex h-8 items-center justify-center gap-1.5 rounded-lg border border-white/12 bg-white/[0.04] px-2.5 text-[11px] font-semibold text-[#E5DBC9] hover:bg-white/10 hover:text-white transition-colors"
                                >
                                    <ExternalLink className="h-3 w-3" aria-hidden="true" />
                                    <span>Public Site</span>
                                </Link>
                                <ThemeToggle tone="dark" />
                            </div>
                        </>
                    )}
                </div>
            </aside>

            {/* ===== Mobile Top Header ===== */}
            <header className="md:hidden sticky top-0 z-40 bg-[#1E1915] text-[#FBF7EF] border-b border-[#332B24] pt-safe">
                <div className="airmail-stripe h-1 w-full" aria-hidden="true" />
                <div className="flex h-14 items-center justify-between gap-2 px-3.5">
                    <div className="flex items-center gap-2.5 min-w-0">
                        <Link
                            href="/dashboard"
                            className="shrink-0"
                            aria-label="Control Desk"
                        >
                            <StampMark size={30} />
                        </Link>
                        <div className="min-w-0">
                            <p className="font-heading text-sm font-extrabold leading-tight truncate text-white">
                                {currentTitle}
                            </p>
                            <p className="font-mono text-[10px] uppercase tracking-wider text-[#F5B700] truncate">
                                {ROLE_LABELS[user.role] || user.role}
                            </p>
                        </div>
                    </div>

                    <div className="flex items-center gap-1.5 shrink-0">
                        <button
                            type="button"
                            onClick={() => {
                                triggerHaptic("light");
                                setPaletteOpen(true);
                            }}
                            aria-label="Search admin tools, offices, and places"
                            className="tap inline-flex h-9 w-9 items-center justify-center rounded-xl border border-white/15 bg-white/[0.06] text-white"
                        >
                            <Search className="h-4 w-4" aria-hidden="true" />
                        </button>
                        <ThemeToggle tone="dark" />
                    </div>
                </div>
            </header>

            {/* ===== Main Workspace Content ===== */}
            <div className="flex-1 min-w-0 pb-6 md:pb-10">
                <div className="mx-auto w-full max-w-6xl px-4 py-5 sm:px-6 lg:px-8 md:py-7">
                    {children}
                </div>
            </div>

            {/* ===== Mobile Bottom Tab Bar ===== */}
            <nav
                data-mobile-tabbar=""
                aria-label="Admin Navigation"
                className="md:hidden fixed inset-x-0 bottom-0 z-[80] border-t border-border bg-card/95 backdrop-blur-md pb-safe select-none"
            >
                <ul
                    className={cn(
                        "grid h-[var(--tabbar-h)]",
                        mobileTabs.length === 4 ? "grid-cols-5" : "grid-cols-4"
                    )}
                >
                    {mobileTabs.map((item) => {
                        const Icon = item.icon;
                        const active = item.active && !moreOpen;
                        return (
                            <li key={item.href}>
                                <Link
                                    href={item.href}
                                    onClick={() => triggerHaptic("light")}
                                    aria-current={active ? "page" : undefined}
                                    className={cn(
                                        "tap flex h-full flex-col items-center justify-center gap-1 text-[11px] font-bold",
                                        active ? "text-primary" : "text-muted-foreground"
                                    )}
                                >
                                    <span className="relative flex h-7 w-11 items-center justify-center rounded-full">
                                        {active && (
                                            <span
                                                aria-hidden="true"
                                                className="absolute inset-0 rounded-full bg-primary/12"
                                            />
                                        )}
                                        <Icon
                                            className="relative z-10 h-[1.15rem] w-[1.15rem]"
                                            strokeWidth={active ? 2.4 : 2}
                                            aria-hidden="true"
                                        />
                                        {typeof item.badge === "number" && item.badge > 0 && (
                                            <span className="absolute -right-0.5 -top-0.5 z-20 flex h-4 min-w-[16px] items-center justify-center rounded-full bg-primary px-1 font-mono text-[9px] font-bold text-primary-foreground ring-2 ring-card">
                                                {item.badge > 99 ? "99+" : item.badge}
                                            </span>
                                        )}
                                    </span>
                                    <span className="leading-none">{item.label}</span>
                                </Link>
                            </li>
                        );
                    })}
                    <li>
                        <button
                            type="button"
                            onClick={() => {
                                triggerHaptic("light");
                                setMoreOpen(true);
                            }}
                            aria-haspopup="dialog"
                            aria-expanded={moreOpen}
                            className={cn(
                                "tap flex h-full w-full flex-col items-center justify-center gap-1 text-[11px] font-bold",
                                moreOpen ? "text-primary" : "text-muted-foreground"
                            )}
                        >
                            <span className="relative flex h-7 w-11 items-center justify-center rounded-full">
                                {moreOpen && (
                                    <span
                                        aria-hidden="true"
                                        className="absolute inset-0 rounded-full bg-primary/12"
                                    />
                                )}
                                <Menu className="relative z-10 h-[1.15rem] w-[1.15rem]" aria-hidden="true" />
                            </span>
                            <span className="leading-none">More</span>
                        </button>
                    </li>
                </ul>
            </nav>

            {/* ===== Mobile More Sheet ===== */}
            <Sheet open={moreOpen} onOpenChange={setMoreOpen}>
                <SheetContent
                    title="Operations & Account"
                    description={`${user.name} (${ROLE_LABELS[user.role] || user.role})`}
                    bodyClassName="space-y-5"
                >
                    {isModeratorPlus && (
                        <div>
                            <p className="text-[11px] font-mono font-bold uppercase tracking-wider text-muted-foreground mb-2">
                                Content &amp; System
                            </p>
                            <div className="grid grid-cols-2 gap-2">
                                {isAdminPlus && (
                                    <Link
                                        href="/dashboard/add"
                                        onClick={() => setMoreOpen(false)}
                                        className="tap flex min-h-[46px] items-center gap-2.5 rounded-xl border border-[#F5B700]/60 bg-[#F5B700]/15 p-3 text-sm font-bold text-foreground hover:bg-[#F5B700]/25"
                                    >
                                        <PlusCircle className="h-4 w-4 text-[#9A6F00] dark:text-[#F5B700] shrink-0" />
                                        <span className="truncate">Add Office</span>
                                    </Link>
                                )}
                                <Link
                                    href="/dashboard/news"
                                    onClick={() => setMoreOpen(false)}
                                    className="tap flex min-h-[46px] items-center gap-2.5 rounded-xl border border-border bg-card p-3 text-sm font-bold text-foreground hover:bg-muted"
                                >
                                    <FileText className="h-4 w-4 text-primary shrink-0" />
                                    <span className="truncate">Newsroom</span>
                                </Link>
                                {secondaryLinks.map((item) => {
                                    const Icon = item.icon;
                                    return (
                                        <Link
                                            key={item.href}
                                            href={item.href}
                                            onClick={() => setMoreOpen(false)}
                                            className={cn(
                                                "tap flex min-h-[46px] items-center gap-2.5 rounded-xl border p-3 text-sm font-bold",
                                                item.active
                                                    ? "border-primary bg-primary/10 text-primary"
                                                    : "border-border bg-card text-foreground hover:bg-muted"
                                            )}
                                        >
                                            <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                                            <span className="truncate">{item.label}</span>
                                        </Link>
                                    );
                                })}
                            </div>
                        </div>
                    )}

                    <div>
                        <p className="text-[11px] font-mono font-bold uppercase tracking-wider text-muted-foreground mb-2">
                            Language
                        </p>
                        <div className="grid grid-cols-3 gap-2">
                            {(
                                [
                                    { code: "en", label: "English" },
                                    { code: "si", label: "සිංහල" },
                                    { code: "ta", label: "தமிழ்" },
                                ] as Array<{ code: AppLocale; label: string }>
                            ).map((lang) => (
                                <button
                                    key={lang.code}
                                    type="button"
                                    onClick={() => {
                                        triggerHaptic("selection");
                                        setLocale(lang.code);
                                    }}
                                    className={cn(
                                        "tap min-h-[42px] rounded-xl border px-2 text-xs font-bold",
                                        locale === lang.code
                                            ? "border-primary bg-primary text-primary-foreground"
                                            : "border-border bg-card text-foreground"
                                    )}
                                >
                                    {lang.label}
                                </button>
                            ))}
                        </div>
                    </div>

                    <div className="space-y-2 pt-2 border-t border-border">
                        <Link
                            href="/"
                            onClick={() => setMoreOpen(false)}
                            className="tap flex min-h-[44px] w-full items-center justify-center gap-2 rounded-xl border border-border bg-card px-4 text-sm font-bold text-foreground"
                        >
                            <ExternalLink className="h-4 w-4" aria-hidden="true" />
                            <span>Open Public Directory</span>
                        </Link>
                        <button
                            type="button"
                            onClick={() => signOut({ callbackUrl: "/" })}
                            className="tap flex min-h-[44px] w-full items-center justify-center gap-2 rounded-xl border border-destructive/30 bg-destructive/10 px-4 text-sm font-bold text-destructive"
                        >
                            <LogOut className="h-4 w-4" aria-hidden="true" />
                            <span>Sign Out ({user.email})</span>
                        </button>
                    </div>
                </SheetContent>
            </Sheet>

            {/* ===== Upgraded Command Palette ===== */}
            <AdminCommandPalette
                open={paletteOpen}
                onOpenChange={setPaletteOpen}
                userRole={user.role}
            />
        </div>
    );
}
