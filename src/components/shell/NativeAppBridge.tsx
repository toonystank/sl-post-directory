"use client";

import * as React from "react";
import { useTheme } from "next-themes";
import { usePathname, useRouter } from "@/navigation";
import { stripLocalePrefix } from "@/lib/locale";
import { showNativeToast } from "./NativeToast";
import { triggerHaptic } from "@/lib/haptics";
import { ensureLocalOfficeIndex } from "@/lib/office-index-client";

const LIGHT_THEME_COLOR = "#FBF7EF";
const DARK_THEME_COLOR = "#14110E";
const PREFETCH_TABS = ["/", "/calculator", "/browse", "/track", "/blog"];

type WindowWithCapacitor = Window & {
    Capacitor?: { isNativePlatform?: () => boolean };
};

function isCapacitorNative(): boolean {
    return (
        typeof window !== "undefined" &&
        Boolean((window as WindowWithCapacitor).Capacitor?.isNativePlatform?.())
    );
}

function isEditableElement(el: Element | null): boolean {
    if (!el || !(el instanceof HTMLElement)) return false;
    const tag = el.tagName;
    return tag === "INPUT" || tag === "TEXTAREA" || tag === "SELECT" || el.isContentEditable;
}

function setTabbarKeyboardOpen(open: boolean): void {
    const tabbar = document.querySelector<HTMLElement>("[data-mobile-tabbar]");
    if (!tabbar) return;
    if (open) {
        if (tabbar.dataset.keyboardOpen !== "true") {
            tabbar.dataset.keyboardOpen = "true";
        }
    } else if ("keyboardOpen" in tabbar.dataset) {
        delete tabbar.dataset.keyboardOpen;
    }
}

/**
 * Web/PWA + Capacitor native-feel bridge:
 * - Keeps `<meta name="theme-color">` and Capacitor `SystemBars` synchronized with Day Post / Night Mail.
 * - Tracks soft-keyboard visibility via `visualViewport` and `@capacitor/keyboard` to tuck `[data-mobile-tabbar]`.
 * - Smoothly hides native SplashScreen on first paint, handles Android hardware back button, and warms tab routes.
 */
export default function NativeAppBridge() {
    const { resolvedTheme } = useTheme();
    const pathname = usePathname() || "/";
    const router = useRouter();
    const baseHeightRef = React.useRef<number>(0);
    const pathnameRef = React.useRef<string>(stripLocalePrefix(pathname));
    const lastBackPressRef = React.useRef<number>(0);

    React.useEffect(() => {
        pathnameRef.current = stripLocalePrefix(pathname);
    }, [pathname]);

    React.useEffect(() => {
        if (typeof document === "undefined") return;
        const isDark = resolvedTheme === "dark";
        const color = isDark ? DARK_THEME_COLOR : LIGHT_THEME_COLOR;
        let meta = document.querySelector<HTMLMetaElement>('meta[name="theme-color"][data-lpd-dynamic="true"]');
        if (!meta) {
            meta = document.createElement("meta");
            meta.name = "theme-color";
            meta.setAttribute("data-lpd-dynamic", "true");
            document.head.appendChild(meta);
        }
        meta.content = color;

        if (isCapacitorNative()) {
            void import("@capacitor/core")
                .then(({ SystemBars, SystemBarsStyle }) =>
                    SystemBars.setStyle({
                        style: isDark ? SystemBarsStyle.Dark : SystemBarsStyle.Light,
                    })
                )
                .catch(() => {});
        }
    }, [resolvedTheme]);

    React.useEffect(() => {
        if (typeof window === "undefined" || typeof document === "undefined") return;
        if (!isCapacitorNative()) return;

        let active = true;
        document.documentElement.dataset.nativeApp = "true";

        const rafId = window.requestAnimationFrame(() => {
            void import("@capacitor/splash-screen")
                .then(({ SplashScreen }) => SplashScreen.hide({ fadeOutDuration: 180 }))
                .catch(() => {});
        });

        const prefetchTimer = window.setTimeout(() => {
            for (const route of PREFETCH_TABS) {
                try {
                    router.prefetch(route);
                } catch {
                    // Ignore prefetch errors
                }
            }
            void ensureLocalOfficeIndex().catch(() => {});
        }, 300);

        const listenerHandles: Array<{ remove: () => Promise<void> }> = [];

        void import("@capacitor/keyboard")
            .then(async ({ Keyboard }) => {
                if (!active) return;
                const handles = await Promise.all([
                    Keyboard.addListener("keyboardWillShow", () => setTabbarKeyboardOpen(true)),
                    Keyboard.addListener("keyboardDidShow", () => setTabbarKeyboardOpen(true)),
                    Keyboard.addListener("keyboardWillHide", () => setTabbarKeyboardOpen(false)),
                    Keyboard.addListener("keyboardDidHide", () => setTabbarKeyboardOpen(false)),
                ]);
                if (!active) {
                    handles.forEach((h) => void h.remove().catch(() => {}));
                    return;
                }
                listenerHandles.push(...handles);
            })
            .catch(() => {});

        void import("@capacitor/app")
            .then(async ({ App }) => {
                if (!active) return;
                const handle = await App.addListener("backButton", ({ canGoBack }) => {
                    const openDialog = document.querySelector('[role="dialog"][data-state="open"]');
                    if (openDialog) {
                        document.dispatchEvent(new KeyboardEvent("keydown", { key: "Escape", bubbles: true }));
                        return;
                    }

                    if (pathnameRef.current !== "/") {
                        if (canGoBack || window.history.length > 1) {
                            window.history.back();
                        } else {
                            router.push("/");
                        }
                        return;
                    }

                    const now = Date.now();
                    if (now - lastBackPressRef.current < 2000) {
                        void App.exitApp();
                    } else {
                        lastBackPressRef.current = now;
                        triggerHaptic("light");
                        showNativeToast("Press back again to exit", 1800);
                    }
                });
                if (!active) {
                    void handle.remove().catch(() => {});
                    return;
                }
                listenerHandles.push(handle);
            })
            .catch(() => {});

        return () => {
            active = false;
            window.cancelAnimationFrame(rafId);
            window.clearTimeout(prefetchTimer);
            delete document.documentElement.dataset.nativeApp;
            listenerHandles.forEach((h) => void h.remove().catch(() => {}));
        };
    }, [router]);

    React.useEffect(() => {
        if (typeof window === "undefined" || typeof document === "undefined") return;
        const vv = window.visualViewport;
        if (!vv) return;

        baseHeightRef.current = Math.max(window.innerHeight, vv.height);

        const syncKeyboardState = () => {
            if (window.innerWidth >= 768) {
                setTabbarKeyboardOpen(false);
                return;
            }
            const focusedEditable = isEditableElement(document.activeElement);
            if (!focusedEditable) {
                baseHeightRef.current = Math.max(window.innerHeight, vv.height);
                setTabbarKeyboardOpen(false);
                return;
            }
            const baseline = Math.max(window.innerHeight, baseHeightRef.current);
            setTabbarKeyboardOpen(baseline - vv.height > 140);
        };

        const handleOrientationChange = () => {
            window.setTimeout(() => {
                baseHeightRef.current = Math.max(window.innerHeight, vv.height);
                syncKeyboardState();
            }, 120);
        };

        vv.addEventListener("resize", syncKeyboardState);
        document.addEventListener("focusin", syncKeyboardState);
        document.addEventListener("focusout", syncKeyboardState);
        window.addEventListener("orientationchange", handleOrientationChange);

        return () => {
            vv.removeEventListener("resize", syncKeyboardState);
            document.removeEventListener("focusin", syncKeyboardState);
            document.removeEventListener("focusout", syncKeyboardState);
            window.removeEventListener("orientationchange", handleOrientationChange);
            setTabbarKeyboardOpen(false);
        };
    }, []);

    return null;
}
