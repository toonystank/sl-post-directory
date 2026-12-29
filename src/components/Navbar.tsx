"use client";

import * as React from "react";
import { Link, usePathname, useRouter } from "@/navigation";
import { useSession, signOut } from "next-auth/react";
import { useTranslations } from "next-intl";
import { ThemeToggle } from "./theme-toggle";
import {
    ArrowLeft,
    Bookmark,
    ChevronDown,
    Download,
    FileText,
    LayoutDashboard,
    LogOut,
    MapPin,
    ShieldCheck,
    SlidersHorizontal,
    User,
} from "lucide-react";
import { m } from "motion/react";
import { cn } from "@/lib/utils";
import { Button } from "./ui/button";
import LanguageSwitcher from "./LanguageSwitcher";
import CurrencySwitcher from "./CurrencySwitcher";
import StampLogo from "./brand/StampLogo";
import { useInstantLocale, type AppLocale } from "@/context/InstantLocaleContext";
import { usePWA } from "@/context/PWAContext";
import { useStaffStation } from "@/context/StaffStationContext";
import StaffStationSheet from "@/components/staff/StaffStationSheet";
import { triggerHaptic } from "@/lib/haptics";
import { stripLocalePrefix } from "@/lib/locale";

const LOCALE_CYCLE: AppLocale[] = ["en", "si", "ta"];

/**
 * Global header.
 * - md and up: air-mail disclaimer strip + masthead with nav.
 * - mobile: compact native-style app bar (logo on home, back + title elsewhere).
 */
export default function Navbar() {
    const rawPathname = usePathname() || "/";
    const pathname = stripLocalePrefix(rawPathname);
    const router = useRouter();
    const { data: session } = useSession();
    const t = useTranslations("Nav");
    const tApp = useTranslations("App");
    const tInstall = useTranslations("Install");
    const tStaff = useTranslations("Staff");
    const { locale, setLocale, prefetchLocale } = useInstantLocale();
    const { isInstalled, canNativePrompt, isIOS, triggerInstall, isOfflineFallbackPage } = usePWA();
    const { station, hydrated: stationHydrated } = useStaffStation();
    const [scrolled, setScrolled] = React.useState(false);
    const [hasMounted, setHasMounted] = React.useState(false);
    const [stationSheetOpen, setStationSheetOpen] = React.useState(false);
    const [accountMenuOpen, setAccountMenuOpen] = React.useState(false);
    const accountMenuRef = React.useRef<HTMLDivElement>(null);

    React.useEffect(() => {
        if (!accountMenuOpen) return;
        const onClickOutside = (e: MouseEvent) => {
            if (accountMenuRef.current && !accountMenuRef.current.contains(e.target as Node)) {
                setAccountMenuOpen(false);
            }
        };
        const onEsc = (e: KeyboardEvent) => {
            if (e.key === "Escape") setAccountMenuOpen(false);
        };
        document.addEventListener("mousedown", onClickOutside);
        document.addEventListener("keydown", onEsc);
        return () => {
            document.removeEventListener("mousedown", onClickOutside);
            document.removeEventListener("keydown", onEsc);
        };
    }, [accountMenuOpen]);

    const activeStation = stationHydrated ? station : null;
    const mobileStationLabel = activeStation
        ? activeStation.shortCode ||
          (activeStation.name.length > 7
              ? `${activeStation.name.slice(0, 6)}…`
              : activeStation.name)
        : "";

    const localeShort = locale === "si" ? "සිං" : locale === "ta" ? "த" : "EN";
    const nextLocale = LOCALE_CYCLE[(LOCALE_CYCLE.indexOf(locale) + 1) % LOCALE_CYCLE.length];

    React.useEffect(() => {
        setHasMounted(true);
        const onScroll = () => setScrolled(window.scrollY > 4);
        onScroll();
        window.addEventListener("scroll", onScroll, { passive: true });
        const onOpenStationSheet = () => setStationSheetOpen(true);
        window.addEventListener("lpd:open-station-sheet", onOpenStationSheet);
        return () => {
            window.removeEventListener("scroll", onScroll);
            window.removeEventListener("lpd:open-station-sheet", onOpenStationSheet);
        };
    }, []);

    const isOfflineFallback =
        pathname.startsWith("/offline") ||
        isOfflineFallbackPage ||
        (!hasMounted && typeof document !== "undefined" && Boolean(document.getElementById("slpost-offline-fallback")));

    if (
        !isOfflineFallback &&
        ["/login", "/register", "/forgot-password", "/reset-password", "/dashboard"].some((p) =>
            pathname.startsWith(p)
        )
    ) {
        return null;
    }

    const user = session?.user as { name?: string | null; email?: string | null; role?: string } | undefined;
    const isAdmin = user?.role === "ADMIN" || user?.role === "SUPER_ADMIN" || user?.role === "MODERATOR";

    const isHome = !isOfflineFallback && pathname === "/";
    const isRatesPage = !isOfflineFallback && (pathname.startsWith("/calculator") || pathname.startsWith("/rates"));
    const isTabRoot = !isOfflineFallback && ["/", "/browse", "/calculator", "/track", "/blog", "/news"].includes(pathname);

    const mobileTitle =
        isOfflineFallback ? tInstall("offlinePageTitle")
        : pathname.startsWith("/browse") ? tApp("tabBrowse")
        : pathname.startsWith("/calculator") || pathname.startsWith("/rates") ? tApp("titleRates")
        : pathname.startsWith("/district/") ? tApp("tabBrowse")
        : pathname.startsWith("/track") ? tApp("titleTrack")
        : pathname === "/blog" || pathname === "/news" ? tApp("titleGuides")
        : pathname.startsWith("/blog/") || pathname.startsWith("/news/") ? tApp("titleGuide")
        : pathname.startsWith("/office/") ? tApp("titleOffice")
        : pathname.startsWith("/place/") ? tApp("tabBrowse")
        : pathname.startsWith("/routing") ? t("routing")
        : pathname.startsWith("/suggest") ? tApp("titleSuggest")
        : pathname.startsWith("/login") ? t("login")
        : pathname.startsWith("/register") ? tApp("titleRegister")
        : pathname.startsWith("/about") ? tApp("titleAbout")
        : pathname.startsWith("/terms") ? tApp("titleTerms")
        : pathname.startsWith("/privacy") ? tApp("titlePrivacy")
        : pathname.startsWith("/account") ? "My Account"
        : pathname.startsWith("/dashboard") ? t("dashboard")
        : "";

    const navItems = [
        { href: "/", label: t("home"), active: isHome, soon: false, beta: false },
        { href: "/calculator", label: t("calculator"), active: !isOfflineFallback && (pathname.startsWith("/calculator") || pathname.startsWith("/rates")), soon: false, beta: false },
        { href: "/browse", label: t("browse"), active: !isOfflineFallback && (pathname.startsWith("/browse") || pathname.startsWith("/office") || pathname.startsWith("/place") || pathname.startsWith("/district")), soon: false, beta: false },
        { href: "/routing", label: t("routing"), active: !isOfflineFallback && pathname.startsWith("/routing"), soon: false, beta: true },
        { href: "/track", label: t("track"), active: !isOfflineFallback && pathname.startsWith("/track"), soon: false, beta: false },
        { href: "/blog", label: t("blog"), active: !isOfflineFallback && (pathname.startsWith("/blog") || pathname.startsWith("/news")), soon: false, beta: false },
        ...(isAdmin ? [{ href: "/dashboard", label: t("dashboard"), active: !isOfflineFallback && pathname.startsWith("/dashboard"), soon: false, beta: false }] : []),
    ];

    const goBack = () => {
        if (typeof window !== "undefined" && window.history.length > 1) window.history.back();
        else router.push("/");
    };

    return (
        <>
            {/* ===== Desktop: disclaimer strip ===== */}
            <div className="hidden md:block border-b border-foreground/10 bg-primary text-primary-foreground">
                <div className="container mx-auto flex h-8 items-center justify-between px-4 text-xs">
                    <span className="font-medium">{tApp("disclaimerShort")}</span>
                    <span className="airmail-stripe h-2 w-24 opacity-90" aria-hidden="true" />
                </div>
            </div>

            <header
                className={cn(
                    "sticky top-0 z-50 w-full pt-safe transition-colors duration-150 bg-background/85 backdrop-blur-xl md:bg-background md:backdrop-blur-none border-b md:border-b-2",
                    scrolled ? "border-border/80 md:border-foreground" : "border-transparent"
                )}
            >
                {/* ===== Mobile app bar ===== */}
                <div className="md:hidden flex h-[52px] items-center gap-2 px-3.5">
                    {isTabRoot && isHome ? (
                        <Link href="/" aria-label={tApp("home")} className="tap">
                            <StampLogo size={30} />
                        </Link>
                    ) : (
                        <>
                            {!isTabRoot && (
                                <button
                                    type="button"
                                    onClick={() => {
                                        triggerHaptic("light");
                                        goBack();
                                    }}
                                    aria-label={tApp("back")}
                                    className="tap -ml-1 inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-muted/70 text-foreground hover:bg-muted"
                                >
                                    <ArrowLeft className="h-[18px] w-[18px]" strokeWidth={2.2} />
                                </button>
                            )}
                            <span className={cn("font-heading text-[17px] font-extrabold [font-stretch:84%] min-w-0 truncate", isTabRoot && "pl-0.5")}>
                                {mobileTitle}
                            </span>
                        </>
                    )}
                    <div className="ml-auto flex items-center gap-1.5 shrink-0">
                        {activeStation && (
                            <button
                                type="button"
                                data-testid="navbar-origin-btn-mobile"
                                aria-label={tStaff("originButtonAria", { station: activeStation.name })}
                                title={`${activeStation.name}${activeStation.postalCode ? ` (${activeStation.postalCode})` : ""}`}
                                onClick={() => {
                                    triggerHaptic("light");
                                    setStationSheetOpen(true);
                                }}
                                className="tap inline-flex h-8 max-w-[82px] items-center gap-1 rounded-full border border-emerald-700/45 bg-emerald-500/12 px-2 text-[11px] font-extrabold leading-none text-emerald-900 dark:text-emerald-200 shadow-[var(--shadow-elev-1)] hover:bg-emerald-500/20"
                            >
                                <MapPin className="h-3.5 w-3.5 shrink-0 text-emerald-700 dark:text-emerald-300" aria-hidden="true" />
                                <span className="truncate font-mono">{mobileStationLabel}</span>
                            </button>
                        )}
                        {isRatesPage && <CurrencySwitcher compact />}
                        <button
                            type="button"
                            lang={locale}
                            data-testid="mobile-lang-cycle"
                            aria-label={`Switch language (current ${locale.toUpperCase()})`}
                            onPointerEnter={() => prefetchLocale(nextLocale)}
                            onTouchStart={() => prefetchLocale(nextLocale)}
                            onFocus={() => prefetchLocale(nextLocale)}
                            onClick={() => {
                                triggerHaptic("selection");
                                setLocale(nextLocale);
                            }}
                            className="tap inline-flex h-9 min-w-[38px] items-center justify-center rounded-full border border-border bg-card px-2.5 text-[11px] font-extrabold leading-none text-foreground shadow-[var(--shadow-elev-1)] hover:bg-muted/60"
                        >
                            <span>{localeShort}</span>
                        </button>
                        <button
                            type="button"
                            aria-label={tApp("tabMore")}
                            onClick={() => {
                                triggerHaptic("light");
                                window.dispatchEvent(new CustomEvent("lpd:open-more-sheet"));
                            }}
                            className="tap inline-flex h-9 w-9 items-center justify-center rounded-full border border-border bg-card text-foreground shadow-[var(--shadow-elev-1)] hover:bg-muted/60"
                        >
                            <SlidersHorizontal className="h-4 w-4" aria-hidden="true" />
                        </button>
                        {session ? (
                            <Link
                                href="/account"
                                aria-label="My Account"
                                className={cn(
                                    "tap inline-flex h-9 w-9 items-center justify-center rounded-full bg-primary text-xs font-extrabold text-primary-foreground shadow-sm",
                                    isAdmin && "ring-2 ring-secondary ring-offset-1 ring-offset-background"
                                )}
                            >
                                {user?.name?.charAt(0)?.toUpperCase() || (
                                    <User className="h-4 w-4" aria-hidden="true" />
                                )}
                            </Link>
                        ) : (
                            <Link
                                href="/login"
                                aria-label={t("login")}
                                className="tap inline-flex h-9 w-9 items-center justify-center rounded-full border border-border bg-card text-foreground shadow-[var(--shadow-elev-1)] hover:bg-muted/60"
                            >
                                <User className="h-4 w-4" aria-hidden="true" />
                            </Link>
                        )}
                    </div>
                </div>

                {/* ===== Desktop masthead ===== */}
                <div className="hidden md:flex container mx-auto h-16 items-center justify-between gap-3 px-4 overflow-x-clip">
                    <Link href="/" aria-label={tApp("home")} className="tap shrink-0">
                        <StampLogo size={36} />
                    </Link>

                    <nav className="flex flex-1 items-center justify-center gap-0.5 xl:gap-1 text-[0.78rem] lg:text-[0.86rem] xl:text-[0.95rem] font-semibold min-w-0 overflow-x-auto scrollbar-hide">
                        {navItems.map((item) => (
                            <Link
                                key={item.href}
                                href={item.href}
                                onPointerEnter={() => {
                                    try {
                                        router.prefetch(item.href);
                                    } catch {
                                        // Ignore prefetch errors
                                    }
                                    if (item.href === "/browse") {
                                        void import("@/lib/office-index-client").then((m) =>
                                            m.ensureLocalOfficeIndex()
                                        );
                                    }
                                }}
                                aria-current={item.active ? "page" : undefined}
                                className={cn(
                                    "relative inline-flex items-center gap-1 px-1.5 lg:px-2.5 xl:px-3 py-2 transition-colors whitespace-nowrap shrink-0",
                                    item.active ? "text-foreground" : "text-muted-foreground hover:text-foreground"
                                )}
                            >
                                <span>{item.label}</span>
                                {item.beta && (
                                    <span className="hidden lg:inline-flex rounded bg-amber-500/20 px-1 py-px font-mono text-[9px] font-extrabold uppercase tracking-tight text-amber-900 dark:text-amber-300">
                                        Beta
                                    </span>
                                )}
                                {item.soon && (
                                    <span className="hidden xl:inline-flex rounded bg-secondary/70 px-1 py-px font-mono text-[9px] font-bold uppercase tracking-tight text-secondary-foreground">
                                        Soon
                                    </span>
                                )}
                                {item.active && (
                                    <m.span
                                        layoutId="desktop-nav-underline"
                                        transition={{ type: "spring", stiffness: 460, damping: 34 }}
                                        className="absolute inset-x-1.5 lg:inset-x-2.5 xl:inset-x-3 -bottom-[13px] h-[3px] bg-primary"
                                    />
                                )}
                            </Link>
                        ))}
                    </nav>

                    <div className="flex items-center gap-1.5 lg:gap-2 shrink-0">
                        {!isInstalled && (canNativePrompt || isIOS) && (
                            <Button
                                type="button"
                                variant="outline"
                                size="sm"
                                onClick={() => void triggerInstall()}
                                data-testid="navbar-install-btn"
                                className="rounded-full gap-1.5 px-3 whitespace-nowrap shrink-0 border-foreground/40"
                            >
                                <Download className="h-3.5 w-3.5" aria-hidden="true" />
                                <span>{tInstall("install")}</span>
                            </Button>
                        )}
                        {activeStation && (
                            <button
                                type="button"
                                data-testid="navbar-origin-btn-desktop"
                                aria-label={tStaff("originButtonAria", { station: activeStation.name })}
                                title={`${activeStation.name}${activeStation.postalCode ? ` (${activeStation.postalCode})` : ""}`}
                                onClick={() => {
                                    triggerHaptic("light");
                                    setStationSheetOpen(true);
                                }}
                                className="tap inline-flex h-8 items-center gap-1.5 rounded-full border border-emerald-700/45 bg-emerald-500/12 px-2.5 text-xs font-bold text-emerald-900 dark:text-emerald-200 hover:bg-emerald-500/20"
                            >
                                <MapPin className="h-3.5 w-3.5 shrink-0 text-emerald-700 dark:text-emerald-300" aria-hidden="true" />
                                <span className="max-w-[110px] truncate">{activeStation.name}</span>
                            </button>
                        )}
                        {isRatesPage && <CurrencySwitcher />}
                        <LanguageSwitcher />
                        <ThemeToggle />
                        {session ? (
                            <div className="relative" ref={accountMenuRef}>
                                <button
                                    type="button"
                                    onClick={() => setAccountMenuOpen((o) => !o)}
                                    aria-expanded={accountMenuOpen}
                                    aria-haspopup="menu"
                                    className="inline-flex items-center gap-2 rounded-full border border-border bg-card p-1 pr-2.5 text-sm hover:bg-muted transition-colors shadow-xs"
                                >
                                    <span className="flex h-7 w-7 items-center justify-center rounded-full bg-primary text-xs font-bold text-primary-foreground">
                                        {user?.name?.charAt(0)?.toUpperCase() || <User className="h-3.5 w-3.5" />}
                                    </span>
                                    <span className="hidden lg:inline font-semibold max-w-[110px] truncate">
                                        {user?.name}
                                    </span>
                                    <ChevronDown
                                        className={cn(
                                            "h-3.5 w-3.5 text-muted-foreground transition-transform",
                                            accountMenuOpen && "rotate-180"
                                        )}
                                    />
                                </button>

                                {accountMenuOpen && (
                                    <div
                                        role="menu"
                                        className="absolute right-0 mt-2 w-64 rounded-2xl border border-border bg-card shadow-xl overflow-hidden z-50"
                                    >
                                        <div className="bg-[#1E1915] text-[#FBF7EF] px-4 py-3 border-b border-border/50">
                                            <p className="text-sm font-bold truncate">{user?.name}</p>
                                            <p className="text-[11px] text-[#CFC4B4] truncate">
                                                {user?.email}
                                            </p>
                                            <span className="mt-1.5 inline-flex rounded-full bg-white/10 px-2 py-0.5 font-mono text-[9px] font-bold uppercase tracking-wider text-[#F5B700]">
                                                {(user?.role || "CONTRIBUTOR").replace("_", " ")}
                                            </span>
                                        </div>

                                        <div className="p-1.5 space-y-0.5">
                                            <Link
                                                href="/account"
                                                onClick={() => setAccountMenuOpen(false)}
                                                className="flex items-center gap-2.5 rounded-xl px-3 py-2 text-xs font-semibold hover:bg-muted transition-colors"
                                            >
                                                <Bookmark className="h-4 w-4 text-primary" />
                                                <span>My Profile &amp; Saved</span>
                                            </Link>
                                            <Link
                                                href="/account?tab=contributions"
                                                onClick={() => setAccountMenuOpen(false)}
                                                className="flex items-center gap-2.5 rounded-xl px-3 py-2 text-xs font-semibold hover:bg-muted transition-colors"
                                            >
                                                <FileText className="h-4 w-4 text-muted-foreground" />
                                                <span>My Contributions</span>
                                            </Link>
                                            <Link
                                                href="/account?tab=security"
                                                onClick={() => setAccountMenuOpen(false)}
                                                className="flex items-center gap-2.5 rounded-xl px-3 py-2 text-xs font-semibold hover:bg-muted transition-colors"
                                            >
                                                <ShieldCheck className="h-4 w-4 text-muted-foreground" />
                                                <span>Security &amp; Active Devices</span>
                                            </Link>
                                            {isAdmin && (
                                                <Link
                                                    href="/dashboard"
                                                    onClick={() => setAccountMenuOpen(false)}
                                                    className="flex items-center gap-2.5 rounded-xl px-3 py-2 text-xs font-bold text-primary bg-primary/8 hover:bg-primary/14 transition-colors"
                                                >
                                                    <LayoutDashboard className="h-4 w-4" />
                                                    <span>Admin Control Desk</span>
                                                </Link>
                                            )}
                                        </div>

                                        <div className="border-t border-border p-1.5">
                                            <button
                                                type="button"
                                                onClick={() => {
                                                    setAccountMenuOpen(false);
                                                    void signOut({ callbackUrl: "/" });
                                                }}
                                                className="flex w-full items-center gap-2.5 rounded-xl px-3 py-2 text-xs font-semibold text-destructive hover:bg-destructive/10 transition-colors"
                                            >
                                                <LogOut className="h-4 w-4" />
                                                <span>{t("logout")}</span>
                                            </button>
                                        </div>
                                    </div>
                                )}
                            </div>
                        ) : (
                            <Button asChild size="sm" className="rounded-full px-4">
                                <Link href="/login">{t("login")}</Link>
                            </Button>
                        )}
                    </div>
                </div>
            </header>
            <StaffStationSheet open={stationSheetOpen} onOpenChange={setStationSheetOpen} />
        </>
    );
}
