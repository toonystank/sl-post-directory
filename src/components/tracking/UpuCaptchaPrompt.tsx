"use client";

import * as React from "react";
import {
    AlertCircle,
    ArrowRight,
    ExternalLink,
    Globe,
    Loader2,
    RefreshCw,
} from "lucide-react";
import { cn } from "@/lib/utils";
import { triggerHaptic } from "@/lib/haptics";
import { getBarcodeCountrySuffix, getUpuTrackingUrl } from "@/lib/tracking/classifier";

interface UpuCaptchaPromptProps {
    barcode: string;
    remainingCount?: number;
    captchaImage: string | null;
    loadingCaptcha: boolean;
    submitting: boolean;
    error: string | null;
    onRefresh: () => void;
    onSubmit: (captchaCode: string) => void;
    onSkip?: () => void;
}

export default function UpuCaptchaPrompt({
    barcode,
    remainingCount = 0,
    captchaImage,
    loadingCaptcha,
    submitting,
    error,
    onRefresh,
    onSubmit,
    onSkip,
}: UpuCaptchaPromptProps) {
    const [code, setCode] = React.useState("");
    const [lastChallengeKey, setLastChallengeKey] = React.useState(`${barcode}::${captchaImage ?? ""}`);
    const inputRef = React.useRef<HTMLInputElement>(null);
    const suffix = getBarcodeCountrySuffix(barcode) || "INTL";

    const challengeKey = `${barcode}::${captchaImage ?? ""}`;
    if (challengeKey !== lastChallengeKey) {
        setLastChallengeKey(challengeKey);
        setCode("");
    }

    React.useEffect(() => {
        inputRef.current?.focus();
    }, [challengeKey]);

    const handleFormSubmit = (e: React.FormEvent) => {
        e.preventDefault();
        const trimmed = code.trim();
        if (!trimmed || submitting || !captchaImage) return;
        triggerHaptic("medium");
        onSubmit(trimmed);
    };

    return (
        <div
            data-testid="upu-captcha-prompt"
            className="animate-fade-slide-up overflow-hidden rounded-2xl border-2 border-foreground bg-card shadow-[4px_4px_0_0_hsl(var(--foreground))]"
        >
            {/* Par Avion stripe */}
            <div className="h-2 w-full par-avion-stripe border-b-2 border-foreground" aria-hidden="true" />

            {/* Par Avion UPU Global header */}
            <div className="flex flex-wrap items-center justify-between gap-2 border-b-2 border-foreground bg-[#1D4E9E] px-4 py-3 text-white">
                <div className="flex items-center gap-2">
                    <Globe className="h-4 w-4 shrink-0" strokeWidth={2.5} />
                    <span className="font-heading text-sm sm:text-base font-extrabold uppercase tracking-tight">
                        UPU Global Track &amp; Trace · Verification
                    </span>
                </div>
                <div className="flex items-center gap-1.5">
                    <span className="rounded border-[1.5px] border-foreground bg-card px-2.5 py-0.5 font-mono text-xs font-extrabold text-foreground">
                        {barcode}
                    </span>
                    <span className="rounded border border-white/40 bg-white/15 px-1.5 py-0.5 font-mono text-[10px] font-bold uppercase text-white">
                        {suffix}
                    </span>
                    {remainingCount > 0 && (
                        <span className="rounded bg-foreground px-2 py-0.5 font-mono text-[10px] font-bold text-background">
                            +{remainingCount} more
                        </span>
                    )}
                </div>
            </div>

            <div className="p-4 sm:p-5 space-y-4">
                <div className="flex flex-wrap items-start justify-between gap-2">
                    <p className="text-xs sm:text-sm text-muted-foreground leading-relaxed flex-1 min-w-0">
                        Enter the <strong>UPU Global Track &amp; Trace</strong> verification stamp below to fetch international dispatch and customs events for{" "}
                        <strong className="font-mono text-foreground">{barcode}</strong>.
                    </p>
                    <a
                        href={getUpuTrackingUrl(barcode)}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="tap shrink-0 inline-flex items-center gap-1 rounded border border-foreground/35 bg-background px-2 py-1 font-mono text-[10px] font-bold text-muted-foreground hover:border-foreground hover:text-foreground"
                        title="Open official UPU Global Track & Trace website"
                    >
                        <span>UPU Portal</span>
                        <ExternalLink className="h-3 w-3" />
                    </a>
                </div>

                {error && (
                    <div
                        role="alert"
                        className="flex items-center gap-2 rounded-xl border-2 border-primary bg-primary/10 px-3.5 py-2.5 text-xs sm:text-sm font-bold text-primary"
                    >
                        <AlertCircle className="h-4 w-4 shrink-0" />
                        <span>{error}</span>
                    </div>
                )}

                <form onSubmit={handleFormSubmit} className="space-y-3.5">
                    {/* Step 1: Framed CAPTCHA Stamp + Refresh */}
                    <div className="flex flex-wrap items-center gap-3">
                        <div className="flex items-center gap-2">
                            <span
                                aria-hidden="true"
                                className="inline-flex h-5 w-5 shrink-0 items-center justify-center rounded-[4px] bg-[#1D4E9E] font-mono text-[11px] font-bold text-white"
                            >
                                1
                            </span>
                            <div className="flex h-12 min-w-[155px] items-center justify-center rounded-lg border-2 border-dashed border-foreground bg-white px-4 shadow-2xs">
                                {loadingCaptcha ? (
                                    <Loader2 className="h-5 w-5 animate-spin text-neutral-600" />
                                ) : captchaImage ? (
                                    /* eslint-disable-next-line @next/next/no-img-element */
                                    <img
                                        src={captchaImage}
                                        alt="UPU Global Track and Trace security code"
                                        className="h-9 w-auto object-contain select-none contrast-125"
                                    />
                                ) : (
                                    <span className="font-mono text-xs text-neutral-500">Unavailable</span>
                                )}
                            </div>
                        </div>

                        <button
                            type="button"
                            onClick={() => {
                                triggerHaptic("light");
                                onRefresh();
                            }}
                            disabled={loadingCaptcha || submitting}
                            className="tap inline-flex h-12 items-center gap-1.5 rounded-lg border-[1.5px] border-foreground bg-background px-3.5 text-xs font-bold text-foreground shadow-[0_2px_0_0_hsl(var(--foreground))] hover:bg-secondary/35 transition-colors disabled:opacity-50"
                            title="Load a new security code image"
                        >
                            <RefreshCw className={cn("h-3.5 w-3.5", loadingCaptcha && "animate-spin")} />
                            <span>New Code</span>
                        </button>
                    </div>

                    {/* Step 2: Code Input + Submit */}
                    <div className="flex flex-col sm:flex-row items-stretch sm:items-center gap-2.5">
                        <div className="flex flex-1 items-center gap-2">
                            <span
                                aria-hidden="true"
                                className="inline-flex h-5 w-5 shrink-0 items-center justify-center rounded-[4px] bg-[#1D4E9E] font-mono text-[11px] font-bold text-white"
                            >
                                2
                            </span>
                            <input
                                ref={inputRef}
                                type="text"
                                value={code}
                                onChange={(e) => setCode(e.target.value)}
                                placeholder="Type the CAPTCHA letters above..."
                                autoComplete="off"
                                autoCapitalize="characters"
                                spellCheck={false}
                                disabled={submitting || loadingCaptcha || !captchaImage}
                                className="h-12 flex-1 rounded-lg border-2 border-foreground bg-background px-3.5 font-mono text-base font-extrabold tracking-widest text-foreground placeholder:font-sans placeholder:text-sm placeholder:font-normal placeholder:tracking-normal placeholder:text-muted-foreground focus:outline-none focus:shadow-[3px_3px_0_0_hsl(var(--foreground))] transition-shadow"
                                required
                            />
                        </div>

                        <div className="flex items-center gap-2">
                            <button
                                type="submit"
                                disabled={submitting || loadingCaptcha || !captchaImage || !code.trim()}
                                className="tap inline-flex h-12 flex-1 sm:flex-initial items-center justify-center gap-2 rounded-lg border-2 border-foreground bg-[#1D4E9E] px-5 font-heading text-sm font-extrabold text-white shadow-[0_2px_0_0_hsl(var(--foreground))] hover:opacity-95 disabled:opacity-50"
                            >
                                {submitting ? (
                                    <>
                                        <Loader2 className="h-4 w-4 animate-spin" />
                                        <span>Checking UPU...</span>
                                    </>
                                ) : (
                                    <>
                                        <span>Verify &amp; Track</span>
                                        <ArrowRight className="h-4 w-4" />
                                    </>
                                )}
                            </button>
                            {onSkip && (
                                <button
                                    type="button"
                                    onClick={() => {
                                        triggerHaptic("light");
                                        onSkip();
                                    }}
                                    disabled={submitting}
                                    className="tap inline-flex h-12 items-center justify-center rounded-lg border-[1.5px] border-foreground/50 bg-background px-3.5 text-xs font-bold text-muted-foreground hover:border-foreground hover:text-foreground"
                                >
                                    Skip
                                </button>
                            )}
                        </div>
                    </div>
                </form>
            </div>
        </div>
    );
}
