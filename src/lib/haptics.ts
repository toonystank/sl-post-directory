"use client";

type WindowWithCapacitor = Window & {
    Capacitor?: { isNativePlatform?: () => boolean };
};

let hapticsModulePromise: Promise<typeof import("@capacitor/haptics")> | null = null;

function isCapacitorNative(): boolean {
    return (
        typeof window !== "undefined" &&
        Boolean((window as WindowWithCapacitor).Capacitor?.isNativePlatform?.())
    );
}

function getCapacitorHaptics() {
    if (!hapticsModulePromise) {
        hapticsModulePromise = import("@capacitor/haptics");
    }
    return hapticsModulePromise;
}

/**
 * Native-feel haptic feedback helper.
 * Uses `@capacitor/haptics` when running inside the native Capacitor shell,
 * falling back to the Web Vibration API on Android browsers / TWA.
 */
export function triggerHaptic(pattern: "light" | "medium" | "success" | "selection" = "light"): void {
    if (isCapacitorNative()) {
        void getCapacitorHaptics()
            .then(({ Haptics, ImpactStyle, NotificationType }) => {
                if (pattern === "success") {
                    return Haptics.notification({ type: NotificationType.Success });
                }
                if (pattern === "medium") {
                    return Haptics.impact({ style: ImpactStyle.Medium });
                }
                if (pattern === "selection") {
                    return Haptics.selectionChanged();
                }
                return Haptics.impact({ style: ImpactStyle.Light });
            })
            .catch(() => {
                // Ignore native haptics failures
            });
        return;
    }

    if (typeof navigator === "undefined" || typeof navigator.vibrate !== "function") {
        return;
    }
    try {
        if (pattern === "success") {
            navigator.vibrate([10, 30, 14]);
        } else if (pattern === "medium") {
            navigator.vibrate(14);
        } else if (pattern === "selection") {
            navigator.vibrate(5);
        } else {
            navigator.vibrate(8);
        }
    } catch {
        // Ignore blocked/unsupported vibration calls
    }
}
