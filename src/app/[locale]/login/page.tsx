"use client";

import { signIn } from "next-auth/react";
import { useState, useRef, Suspense } from "react";
import { useSearchParams } from "next/navigation";
import { useTranslations } from "next-intl";
import {
    Mail,
    Lock,
    AlertCircle,
    CheckCircle2,
    Eye,
    EyeOff,
    ShieldCheck,
    KeyRound,
    RefreshCw,
    ArrowRight,
} from "lucide-react";
import { Link, useRouter } from "@/navigation";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import AuthSplitLayout from "@/components/auth/AuthSplitLayout";
import { cn } from "@/lib/utils";

type TwoFactorMode = "totp" | "backup";

function LoginForm() {
    const t = useTranslations("Auth");
    const [email, setEmail] = useState("");
    const [password, setPassword] = useState("");
    const [showPassword, setShowPassword] = useState(false);
    const [otpDigits, setOtpDigits] = useState<string[]>(["", "", "", "", "", ""]);
    const [backupCode, setBackupCode] = useState("");
    const [show2FA, setShow2FA] = useState(false);
    const [twoFactorMode, setTwoFactorMode] = useState<TwoFactorMode>("totp");
    const [error, setError] = useState("");
    const [unverifiedEmail, setUnverifiedEmail] = useState(false);
    const [resendState, setResendState] = useState<"idle" | "sending" | "sent">("idle");
    const [loading, setLoading] = useState(false);
    const otpRefs = useRef<Array<HTMLInputElement | null>>([]);
    const router = useRouter();
    const searchParams = useSearchParams();

    const isVerified = searchParams.get("verified") === "true";
    const isResetDone = searchParams.get("reset") === "true";
    const rawCallback = searchParams.get("callbackUrl") || "";
    const safeCallback =
        rawCallback.startsWith("/") && !rawCallback.startsWith("//") ? rawCallback : "/dashboard";

    const otpToken = otpDigits.join("");
    const isTokenReady =
        twoFactorMode === "totp" ? otpToken.length === 6 : backupCode.trim().length >= 6;

    const handleOtpChange = (index: number, raw: string) => {
        const digitsOnly = raw.replace(/\D/g, "");
        if (!digitsOnly) {
            const next = [...otpDigits];
            next[index] = "";
            setOtpDigits(next);
            return;
        }
        if (digitsOnly.length > 1) {
            const pasted = digitsOnly.slice(0, 6).split("");
            const next = ["", "", "", "", "", ""];
            pasted.forEach((d, idx) => {
                next[idx] = d;
            });
            setOtpDigits(next);
            const focusIdx = Math.min(pasted.length, 5);
            otpRefs.current[focusIdx]?.focus();
            return;
        }
        const next = [...otpDigits];
        next[index] = digitsOnly;
        setOtpDigits(next);
        if (index < 5) {
            otpRefs.current[index + 1]?.focus();
        }
    };

    const handleOtpKeyDown = (index: number, e: React.KeyboardEvent<HTMLInputElement>) => {
        if (e.key === "Backspace" && !otpDigits[index] && index > 0) {
            otpRefs.current[index - 1]?.focus();
        }
    };

    const handleResendVerification = async () => {
        if (!email.trim()) return;
        setResendState("sending");
        try {
            const res = await fetch("/api/auth/resend-verification", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ email: email.trim() }),
            });
            if (res.ok) {
                setResendState("sent");
            } else {
                setResendState("idle");
            }
        } catch {
            setResendState("idle");
        }
    };

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setLoading(true);
        setError("");
        setUnverifiedEmail(false);

        try {
            const cleanedToken = show2FA
                ? twoFactorMode === "totp"
                    ? otpToken
                    : backupCode.trim()
                : "";

            const res = await signIn("credentials", {
                email: email.trim(),
                password,
                token: cleanedToken,
                redirect: false,
            });

            if (res?.error) {
                if (res.error === "2FA_REQUIRED") {
                    setShow2FA(true);
                    setError("");
                    setTimeout(() => otpRefs.current[0]?.focus(), 50);
                } else if (
                    res.error === "EMAIL_NOT_VERIFIED" ||
                    res.error.toLowerCase().includes("verify your email")
                ) {
                    setUnverifiedEmail(true);
                    setError("Please verify your email address before signing in.");
                } else {
                    setError(res.error);
                }
            } else {
                router.push(safeCallback);
                router.refresh();
            }
        } catch {
            setError("An unexpected error occurred. Please try again.");
        } finally {
            setLoading(false);
        }
    };

    return (
        <AuthSplitLayout
            eyebrow={show2FA ? "Two-Factor Verification" : "Postal Desk · Sign In"}
            title={show2FA ? t("twoFactorTitle") : t("loginTitle")}
            subtitle={show2FA ? t("twoFactorSub") : t("loginSub")}
        >
            {isVerified && !error && (
                <div className="mb-5 p-3.5 rounded-xl bg-emerald-500/10 border border-emerald-600/30 flex items-center gap-3 text-emerald-700 dark:text-emerald-400">
                    <CheckCircle2 className="w-5 h-5 shrink-0" />
                    <p className="text-sm font-medium">{t("verifiedMsg")}</p>
                </div>
            )}

            {isResetDone && !error && (
                <div className="mb-5 p-3.5 rounded-xl bg-emerald-500/10 border border-emerald-600/30 flex items-center gap-3 text-emerald-700 dark:text-emerald-400">
                    <CheckCircle2 className="w-5 h-5 shrink-0" />
                    <p className="text-sm font-medium">
                        Password reset successfully. Sign in with your new password.
                    </p>
                </div>
            )}

            {error && (
                <div
                    role="alert"
                    className="mb-5 p-3.5 rounded-xl bg-destructive/10 border border-destructive/30 space-y-2.5 text-destructive"
                >
                    <div className="flex items-start gap-2.5">
                        <AlertCircle className="w-5 h-5 shrink-0 mt-0.5" />
                        <p className="text-sm font-medium leading-snug">{error}</p>
                    </div>
                    {unverifiedEmail && (
                        <div className="pl-7">
                            {resendState === "sent" ? (
                                <p className="text-xs font-semibold text-emerald-700 dark:text-emerald-400">
                                    Fresh verification link sent! Check your inbox and spam folder.
                                </p>
                            ) : (
                                <button
                                    type="button"
                                    onClick={handleResendVerification}
                                    disabled={resendState === "sending"}
                                    className="inline-flex items-center gap-1.5 text-xs font-bold underline underline-offset-4 hover:opacity-80"
                                >
                                    <RefreshCw
                                        className={cn(
                                            "w-3.5 h-3.5",
                                            resendState === "sending" && "animate-spin"
                                        )}
                                    />
                                    <span>
                                        {resendState === "sending"
                                            ? "Sending verification email..."
                                            : "Resend verification email"}
                                    </span>
                                </button>
                            )}
                        </div>
                    )}
                </div>
            )}

            <form onSubmit={handleSubmit} className="space-y-4">
                {!show2FA ? (
                    <>
                        <div>
                            <label
                                className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1.5"
                                htmlFor="email"
                            >
                                {t("emailLabel")}
                            </label>
                            <div className="relative">
                                <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none text-muted-foreground">
                                    <Mail className="w-4 h-4" aria-hidden="true" />
                                </div>
                                <Input
                                    id="email"
                                    name="email"
                                    type="email"
                                    autoComplete="username"
                                    spellCheck={false}
                                    enterKeyHint="next"
                                    value={email}
                                    onChange={(e) => setEmail(e.target.value)}
                                    className="pl-10 h-11 rounded-xl text-sm bg-background border-border"
                                    placeholder="you@example.com"
                                    required
                                />
                            </div>
                        </div>

                        <div>
                            <div className="flex items-center justify-between mb-1.5">
                                <label
                                    className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground"
                                    htmlFor="password"
                                >
                                    {t("passwordLabel")}
                                </label>
                                <Link
                                    href="/forgot-password"
                                    className="text-xs font-semibold text-primary hover:underline"
                                >
                                    Forgot password?
                                </Link>
                            </div>
                            <div className="relative">
                                <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none text-muted-foreground">
                                    <Lock className="w-4 h-4" aria-hidden="true" />
                                </div>
                                <Input
                                    id="password"
                                    name="password"
                                    type={showPassword ? "text" : "password"}
                                    autoComplete="current-password"
                                    enterKeyHint="done"
                                    value={password}
                                    onChange={(e) => setPassword(e.target.value)}
                                    className="pl-10 pr-11 h-11 rounded-xl text-sm bg-background border-border"
                                    placeholder="••••••••"
                                    required
                                />
                                <button
                                    type="button"
                                    onClick={() => setShowPassword((prev) => !prev)}
                                    aria-label={showPassword ? "Hide password" : "Show password"}
                                    aria-pressed={showPassword}
                                    className="absolute inset-y-0 right-0 flex w-11 items-center justify-center text-muted-foreground hover:text-foreground"
                                >
                                    {showPassword ? (
                                        <EyeOff className="w-4 h-4" aria-hidden="true" />
                                    ) : (
                                        <Eye className="w-4 h-4" aria-hidden="true" />
                                    )}
                                </button>
                            </div>
                        </div>

                        <Button
                            type="submit"
                            disabled={loading}
                            className="w-full h-11 mt-2 rounded-xl text-sm font-bold shadow-sm"
                            size="lg"
                        >
                            <span>{loading ? t("signingIn") : t("signIn")}</span>
                            {!loading && <ArrowRight className="w-4 h-4 ml-1.5" aria-hidden="true" />}
                        </Button>
                    </>
                ) : (
                    <div className="space-y-4">
                        <div className="grid grid-cols-2 gap-1.5 rounded-xl border border-border bg-muted/60 p-1">
                            <button
                                type="button"
                                onClick={() => {
                                    setTwoFactorMode("totp");
                                    setError("");
                                    setTimeout(() => otpRefs.current[0]?.focus(), 30);
                                }}
                                className={cn(
                                    "min-h-[40px] rounded-lg px-3 text-xs font-bold flex items-center justify-center gap-1.5 transition-all",
                                    twoFactorMode === "totp"
                                        ? "bg-card text-foreground shadow-sm border border-border"
                                        : "text-muted-foreground hover:text-foreground"
                                )}
                            >
                                <ShieldCheck className="w-3.5 h-3.5 text-primary" aria-hidden="true" />
                                <span>6-Digit App</span>
                            </button>
                            <button
                                type="button"
                                onClick={() => {
                                    setTwoFactorMode("backup");
                                    setError("");
                                }}
                                className={cn(
                                    "min-h-[40px] rounded-lg px-3 text-xs font-bold flex items-center justify-center gap-1.5 transition-all",
                                    twoFactorMode === "backup"
                                        ? "bg-card text-foreground shadow-sm border border-border"
                                        : "text-muted-foreground hover:text-foreground"
                                )}
                            >
                                <KeyRound className="w-3.5 h-3.5 text-primary" aria-hidden="true" />
                                <span>Backup Code</span>
                            </button>
                        </div>

                        {twoFactorMode === "totp" ? (
                            <div>
                                <label className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-2">
                                    {t("authCodeLabel")}
                                </label>
                                <div className="grid grid-cols-6 gap-2">
                                    {otpDigits.map((digit, idx) => (
                                        <input
                                            key={idx}
                                            ref={(el) => {
                                                otpRefs.current[idx] = el;
                                            }}
                                            type="text"
                                            inputMode="numeric"
                                            autoComplete={idx === 0 ? "one-time-code" : "off"}
                                            maxLength={6}
                                            value={digit}
                                            onChange={(e) => handleOtpChange(idx, e.target.value)}
                                            onKeyDown={(e) => handleOtpKeyDown(idx, e)}
                                            aria-label={`Digit ${idx + 1}`}
                                            className="h-12 w-full rounded-xl border border-border bg-background text-center font-mono text-xl font-bold text-foreground focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
                                        />
                                    ))}
                                </div>
                            </div>
                        ) : (
                            <div>
                                <label
                                    className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1.5"
                                    htmlFor="backupCode"
                                >
                                    Recovery Backup Code
                                </label>
                                <Input
                                    id="backupCode"
                                    type="text"
                                    autoComplete="off"
                                    spellCheck={false}
                                    value={backupCode}
                                    onChange={(e) => setBackupCode(e.target.value.replace(/\s+/g, ""))}
                                    className="h-11 rounded-xl text-center tracking-wider text-base font-mono bg-background"
                                    placeholder="ABCD-EFGH"
                                    maxLength={32}
                                    autoFocus
                                />
                            </div>
                        )}

                        <div className="flex flex-col gap-2 pt-1">
                            <Button
                                type="submit"
                                disabled={loading || !isTokenReady}
                                className="w-full h-11 rounded-xl text-sm font-bold"
                                size="lg"
                            >
                                {loading ? t("verifying") : t("verifyCode")}
                            </Button>

                            <Button
                                type="button"
                                variant="ghost"
                                disabled={loading}
                                className="w-full h-10 rounded-xl text-xs font-semibold"
                                onClick={() => {
                                    setShow2FA(false);
                                    setOtpDigits(["", "", "", "", "", ""]);
                                    setBackupCode("");
                                    setError("");
                                }}
                            >
                                &larr; {t("backToSignIn")}
                            </Button>
                        </div>
                    </div>
                )}
            </form>

            {!show2FA && (
                <div className="mt-6 pt-5 border-t border-border/80 text-center text-sm text-muted-foreground">
                    {t("noAccount")}{" "}
                    <Link href="/register" className="text-primary hover:underline font-semibold">
                        {t("registerLink")}
                    </Link>
                </div>
            )}
        </AuthSplitLayout>
    );
}

export default function LoginPage() {
    const t = useTranslations("Auth");
    return (
        <Suspense
            fallback={
                <div className="min-h-dvh flex items-center justify-center bg-background font-mono text-sm text-muted-foreground">
                    {t("loadingForm")}
                </div>
            }
        >
            <LoginForm />
        </Suspense>
    );
}
