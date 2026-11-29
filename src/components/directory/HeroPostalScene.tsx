"use client";

import * as React from "react";
import { cn } from "@/lib/utils";
import PillarBox, { type PillarBoxIdleScene } from "@/components/brand/PillarBox";
import Postmark from "@/components/brand/Postmark";

export type HeroIdleScene = "drop" | "parcel" | "plane" | "flyby" | "chime" | "cancel";

const SCENE_WEIGHTS: ReadonlyArray<{ scene: HeroIdleScene; weight: number; durationMs: number }> = [
    { scene: "drop", weight: 24, durationMs: 1550 },
    { scene: "parcel", weight: 18, durationMs: 1650 },
    { scene: "plane", weight: 14, durationMs: 1850 },
    { scene: "flyby", weight: 14, durationMs: 1800 },
    { scene: "chime", weight: 15, durationMs: 1600 },
    { scene: "cancel", weight: 15, durationMs: 1700 },
];

const INITIAL_DELAY_MIN_MS = 12000;
const INITIAL_DELAY_MAX_MS = 15000;
const NEXT_DELAY_MIN_MS = 22000;
const NEXT_DELAY_MAX_MS = 40000;
const MAX_PLAYS_PER_IDLE = 6;
const ACTIVITY_THROTTLE_MS = 500;

function randomBetween(min: number, max: number): number {
    return min + Math.floor(Math.random() * (max - min + 1));
}

function pickWeightedScene(exclude: HeroIdleScene | null): { scene: HeroIdleScene; durationMs: number } {
    const pool = SCENE_WEIGHTS.filter((item) => item.scene !== exclude);
    const total = pool.reduce((sum, item) => sum + item.weight, 0);
    let roll = Math.random() * total;
    for (const item of pool) {
        roll -= item.weight;
        if (roll <= 0) return { scene: item.scene, durationMs: item.durationMs };
    }
    return { scene: pool[0].scene, durationMs: pool[0].durationMs };
}

function isUserTyping(): boolean {
    if (typeof document === "undefined") return false;
    const el = document.activeElement;
    if (!el) return false;
    const tag = el.tagName;
    return (
        tag === "INPUT" ||
        tag === "TEXTAREA" ||
        tag === "SELECT" ||
        (el as HTMLElement).isContentEditable
    );
}

/**
 * Schedules occasional, single-shot idle animations only while the hero is visible,
 * the tab is active, the user isn't typing/scrolling, and reduced-motion is off.
 * Uses a single `setTimeout` (no `setInterval`, no `requestAnimationFrame`).
 */
export function useHeroIdleScene(containerRef: React.RefObject<HTMLElement | null>): HeroIdleScene | null {
    const [activeScene, setActiveScene] = React.useState<HeroIdleScene | null>(null);

    React.useEffect(() => {
        const node = containerRef.current;
        if (!node || typeof window === "undefined") return;

        const motionQuery = window.matchMedia?.("(prefers-reduced-motion: reduce)");
        let reducedMotion = motionQuery?.matches ?? false;
        let isTabHidden = document.visibilityState === "hidden";
        let isInViewport = true;
        let playsInIdle = 0;
        let lastScene: HeroIdleScene | null = null;
        let lastActivityAt = 0;
        let nextTimer: number | undefined;
        let clearTimer: number | undefined;

        const clearTimers = () => {
            if (nextTimer !== undefined) {
                window.clearTimeout(nextTimer);
                nextTimer = undefined;
            }
            if (clearTimer !== undefined) {
                window.clearTimeout(clearTimer);
                clearTimer = undefined;
            }
        };

        const scheduleNext = (delayMs: number) => {
            if (nextTimer !== undefined) {
                window.clearTimeout(nextTimer);
                nextTimer = undefined;
            }
            if (reducedMotion || isTabHidden || !isInViewport || playsInIdle >= MAX_PLAYS_PER_IDLE) {
                return;
            }
            nextTimer = window.setTimeout(() => {
                nextTimer = undefined;
                if (reducedMotion || isTabHidden || !isInViewport || playsInIdle >= MAX_PLAYS_PER_IDLE) {
                    return;
                }
                if (isUserTyping()) {
                    scheduleNext(randomBetween(INITIAL_DELAY_MIN_MS, INITIAL_DELAY_MAX_MS));
                    return;
                }
                const picked = pickWeightedScene(lastScene);
                lastScene = picked.scene;
                playsInIdle += 1;
                setActiveScene(picked.scene);

                clearTimer = window.setTimeout(() => {
                    clearTimer = undefined;
                    setActiveScene(null);
                    if (playsInIdle < MAX_PLAYS_PER_IDLE) {
                        scheduleNext(randomBetween(NEXT_DELAY_MIN_MS, NEXT_DELAY_MAX_MS));
                    }
                }, picked.durationMs);
            }, delayMs);
        };

        const handleActivity = () => {
            const now = Date.now();
            if (now - lastActivityAt < ACTIVITY_THROTTLE_MS) return;
            lastActivityAt = now;
            playsInIdle = 0;
            if (clearTimer !== undefined) {
                window.clearTimeout(clearTimer);
                clearTimer = undefined;
                setActiveScene(null);
            }
            scheduleNext(randomBetween(INITIAL_DELAY_MIN_MS, INITIAL_DELAY_MAX_MS));
        };

        const handleVisibilityChange = () => {
            isTabHidden = document.visibilityState === "hidden";
            if (isTabHidden) {
                clearTimers();
                setActiveScene(null);
            } else {
                scheduleNext(randomBetween(INITIAL_DELAY_MIN_MS, INITIAL_DELAY_MAX_MS));
            }
        };

        const handleMotionChange = (event: MediaQueryListEvent) => {
            reducedMotion = event.matches;
            if (reducedMotion) {
                clearTimers();
                setActiveScene(null);
            } else {
                scheduleNext(randomBetween(INITIAL_DELAY_MIN_MS, INITIAL_DELAY_MAX_MS));
            }
        };

        const handleFocusOut = () => {
            if (!isUserTyping() && nextTimer === undefined && clearTimer === undefined) {
                scheduleNext(randomBetween(INITIAL_DELAY_MIN_MS, INITIAL_DELAY_MAX_MS));
            }
        };

        let observer: IntersectionObserver | undefined;
        if (typeof IntersectionObserver !== "undefined") {
            observer = new IntersectionObserver(
                (entries) => {
                    const entry = entries[0];
                    if (!entry) return;
                    const visible = entry.isIntersecting;
                    if (visible === isInViewport) return;
                    isInViewport = visible;
                    if (!isInViewport) {
                        clearTimers();
                        setActiveScene(null);
                    } else {
                        scheduleNext(randomBetween(INITIAL_DELAY_MIN_MS, INITIAL_DELAY_MAX_MS));
                    }
                },
                { threshold: 0.15 }
            );
            observer.observe(node);
        }

        window.addEventListener("pointerdown", handleActivity, { passive: true });
        window.addEventListener("touchstart", handleActivity, { passive: true });
        window.addEventListener("keydown", handleActivity, { passive: true });
        window.addEventListener("scroll", handleActivity, { passive: true });
        document.addEventListener("visibilitychange", handleVisibilityChange);
        document.addEventListener("focusout", handleFocusOut);
        motionQuery?.addEventListener?.("change", handleMotionChange);

        if (!reducedMotion && !isTabHidden) {
            scheduleNext(randomBetween(INITIAL_DELAY_MIN_MS, INITIAL_DELAY_MAX_MS));
        }

        return () => {
            clearTimers();
            observer?.disconnect();
            window.removeEventListener("pointerdown", handleActivity);
            window.removeEventListener("touchstart", handleActivity);
            window.removeEventListener("keydown", handleActivity);
            window.removeEventListener("scroll", handleActivity);
            document.removeEventListener("visibilitychange", handleVisibilityChange);
            document.removeEventListener("focusout", handleFocusOut);
            motionQuery?.removeEventListener?.("change", handleMotionChange);
        };
    }, [containerRef]);

    return activeScene;
}

/**
 * Full-width background flyby layer (`z-0`) rendered behind hero text & pillar.
 * Mounts zero DOM nodes while sleeping.
 */
export function HeroBackgroundFlyby({ activeScene }: { activeScene: HeroIdleScene | null }) {
    if (activeScene !== "plane" && activeScene !== "flyby") {
        return null;
    }

    return (
        <div
            className="pointer-events-none absolute inset-x-0 top-0 h-[135px] md:h-[240px] overflow-hidden z-0"
            aria-hidden="true"
        >
            {activeScene === "plane" ? (
                <>
                    <div className="hero-bg-origami absolute inset-x-0 top-2 md:top-8 opacity-0">
                        <svg
                            className="w-[34px] md:w-[46px] h-auto -rotate-12"
                            viewBox="0 0 46 32"
                            fill="none"
                        >
                            <polygon points="3,18 43,5 20,25" fill="#FFFDF8" stroke="#1D4E9E" strokeWidth="1.6" strokeLinejoin="round" />
                            <polygon points="20,25 43,5 25,29" fill="#D7263D" />
                            <polygon points="15,21 43,5 20,25" fill="#E5EEF9" />
                        </svg>
                    </div>
                    <div className="hero-bg-airdot-1 absolute inset-x-0 top-4 md:top-11 opacity-0">
                        <span className="block h-1.5 w-1.5 rounded-full bg-foreground/70" />
                    </div>
                    <div className="hero-bg-airdot-2 absolute inset-x-0 top-4 md:top-11 opacity-0">
                        <span className="block h-1.5 w-1.5 rounded-full bg-secondary" />
                    </div>
                    <div className="hero-bg-airdot-3 absolute inset-x-0 top-4 md:top-11 opacity-0">
                        <span className="block h-1 w-1 rounded-full bg-primary" />
                    </div>
                </>
            ) : (
                <div className="hero-bg-flyby absolute inset-x-0 top-2 md:top-8 opacity-0">
                    <svg
                        className="w-[62px] md:w-[82px] h-auto -rotate-6"
                        viewBox="0 0 78 36"
                        fill="none"
                    >
                        <path
                            d="M2 24 Q 18 28 36 18"
                            stroke="currentColor"
                            className="text-foreground/45"
                            strokeWidth="1.8"
                            strokeDasharray="3 4"
                            strokeLinecap="round"
                        />
                        <g transform="translate(36, 4) rotate(-8)">
                            <rect x="0" y="2" width="32" height="20" rx="2.5" fill="#FAF4EC" stroke="#1D4E9E" strokeWidth="1.8" />
                            <path d="M1 3.5 L16 14 L31 3.5" stroke="#D7263D" strokeWidth="1.8" fill="none" />
                            <rect x="23" y="5" width="5" height="5" rx="0.7" fill="#D7263D" />
                        </g>
                    </svg>
                </div>
            )}
        </div>
    );
}

/**
 * Shared Sri Lankan PillarBox + Colombo GPO / Kandy postmarks cluster for mobile and desktop hero slots.
 */
export function HeroPostalCluster({
    variant,
    activeScene,
    secondStampCode = "20000",
    secondStampLabel = "KANDY",
}: {
    variant: "mobile" | "desktop";
    activeScene: HeroIdleScene | null;
    secondStampCode?: string;
    secondStampLabel?: string;
}) {
    const isMobile = variant === "mobile";
    const pillarScene: PillarBoxIdleScene =
        activeScene === "drop" || activeScene === "parcel" || activeScene === "chime" ? activeScene : null;

    const rightPmAnim =
        activeScene === "drop"
            ? "hero-pm-thump-r"
            : activeScene === "cancel"
                ? "hero-pm-thump-r-now"
                : activeScene === "plane"
                    ? "hero-pm-slipstream"
                    : activeScene === "chime"
                        ? "hero-pm-nod-r"
                        : undefined;

    const leftPmAnim =
        activeScene === "flyby"
            ? "hero-pm-thump-l"
            : activeScene === "cancel"
                ? "hero-pm-thump-l-delayed"
                : activeScene === "chime"
                    ? "hero-pm-nod-l"
                    : undefined;

    const disableFilter = activeScene !== null;

    return (
        <div
            className={
                isMobile
                    ? "relative shrink-0 md:hidden w-[118px] h-[106px] flex items-end justify-center select-none pointer-events-none"
                    : "relative hidden md:block w-[290px] lg:w-[330px] select-none pointer-events-none"
            }
            aria-hidden="true"
        >
            {/* Transient radial ambient glow (only mounted during an active scene) */}
            {activeScene && (
                <div
                    className="hero-bg-glow pointer-events-none absolute inset-0 rounded-full opacity-0 z-0"
                    style={{
                        background:
                            "radial-gradient(circle, rgba(217,45,46,0.44) 0%, rgba(250,204,21,0.14) 48%, transparent 72%)",
                    }}
                />
            )}

            {/* Parcel burst ring */}
            {activeScene === "parcel" && (
                <div className="hero-reg-ring pointer-events-none absolute inset-2 md:inset-4 rounded-full border-2 border-primary opacity-0 z-0" />
            )}

            {/* Cancellation waves behind cluster */}
            {activeScene === "cancel" && (
                <div className="hero-cancel-waves pointer-events-none absolute -right-2 top-3 md:right-0 md:top-8 z-0 opacity-0 text-foreground/65">
                    <svg className="w-[74px] md:w-[116px] h-auto" viewBox="0 0 110 56" fill="none" stroke="currentColor" strokeWidth="2.6" strokeLinecap="round">
                        <path d="M4 12 q11 -7 22 0 t22 0 t22 0 t22 0" />
                        <path d="M4 23 q11 -7 22 0 t22 0 t22 0 t22 0" />
                        <path d="M4 34 q11 -7 22 0 t22 0 t22 0 t22 0" />
                        <path d="M4 45 q11 -7 22 0 t22 0 t22 0 t22 0" />
                    </svg>
                </div>
            )}

            {/* Colombo GPO Postmark (Top-Right) + Ink Ripple */}
            {(activeScene === "drop" || activeScene === "cancel") && (
                <div
                    className={cn(
                        "pointer-events-none absolute rounded-full border-2 border-primary opacity-0 z-0",
                        isMobile ? "right-0 top-0 w-[58px] h-[58px]" : "right-0 top-1 w-[138px] h-[138px]",
                        activeScene === "drop" ? "hero-ripple-right" : "hero-ripple-right-now"
                    )}
                />
            )}
            <div className={cn("absolute z-0", isMobile ? "right-0 top-0" : "right-0 top-1", rightPmAnim)}>
                <Postmark
                    code="00100"
                    size={isMobile ? "md" : "lg"}
                    boxSize={isMobile ? 58 : undefined}
                    tone="ink"
                    rotate={isMobile ? 14 : 16}
                    label="COLOMBO GPO"
                    bottomLabel="ශ්‍රී ලංකා · SRI LANKA"
                    date="17 NOV 26"
                    time="AM 10.30"
                    bay="A"
                    disableFilter={disableFilter}
                    className="rounded-full bg-background"
                />
            </div>

            {/* Kandy Postmark (Bottom-Left) + Ink Ripple */}
            {(activeScene === "flyby" || activeScene === "cancel") && (
                <div
                    className={cn(
                        "hero-ripple-left pointer-events-none absolute rounded-full border-2 border-secondary opacity-0 z-0",
                        isMobile ? "left-0 bottom-1.5 w-[58px] h-[58px]" : "left-0 bottom-7 w-[138px] h-[138px]"
                    )}
                />
            )}
            <div className={cn("absolute z-0", isMobile ? "left-0 bottom-1.5" : "left-0 bottom-7", leftPmAnim)}>
                <Postmark
                    code={secondStampCode}
                    size={isMobile ? "md" : "lg"}
                    boxSize={isMobile ? 58 : undefined}
                    tone="ink"
                    rotate={isMobile ? -16 : -18}
                    label={secondStampLabel}
                    bottomLabel="ශ්‍රී ලංකා · SRI LANKA"
                    date="17 NOV 26"
                    time="PM 14.00"
                    bay="C"
                    disableFilter={disableFilter}
                    className="rounded-full bg-background"
                />
            </div>

            <PillarBox
                idleScene={pillarScene}
                className={isMobile ? "relative z-10 w-[70px] h-auto" : "relative z-10 w-[190px] lg:w-[215px] mx-auto"}
            />
        </div>
    );
}
