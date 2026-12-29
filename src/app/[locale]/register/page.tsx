"use client";

import { useState, useMemo } from "react";
import { useTranslations } from "next-intl";
import { Mail, Lock, AlertCircle, UserPlus, User, Eye, EyeOff, Check } from "lucide-react";
import { Link } from "@/navigation";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import AuthSplitLayout from "@/components/auth/AuthSplitLayout";
import { Turnstile } from "@marsidev/react-turnstile";
import { cn } from "@/lib/utils";

function evaluatePasswordStrength(pw: string) {
    let score = 0;
    const hasLength = pw.length >= 8;
    const hasUpperLower = /[a-z]/.test(pw) && /[A-Z]/.test(pw);
    const hasNumber = /\d/.test(pw);
    const hasSymbol = /[^A-Za-z0-9]/.test(pw);

    if (hasLength) score++;
    if (hasUpperLower) score++;
    if (hasNumber) score++;
    if (hasSymbol || pw.length >= 12) score++;

    const label =
        score <= 1 ? "Weak" : score === 2 ? "Fair" : score === 3 ? "Good" : "Strong";
    const barColor =
        score <= 1
            ? "bg-destructive"
            : score === 2
              ? "bg-amber-500"
              : score === 3
                ? "bg-emerald-500"
                : "bg-emerald-600";

    return { score, label, barColor, hasLength, hasUpperLower, hasNumber };
}

export default function RegisterPage() {
    const t = useTranslations("Auth");
    const [name, setName] = useState("");
    const [email, setEmail] = useState("");
    const [password, setPassword] = useState("");
    const [showPassword, setShowPassword] = useState(false);
    const [turnstileToken, setTurnstileToken] = useState<string | null>(null);
    const [error, setError] = useState("");
    const [success, setSuccess] = useState("");
    const [loading, setLoading] = useState(false);

    const turnstileSiteKey = process.env.NEXT_PUBLIC_TURNSTILE_SITE_KEY;
    const strength = useMemo(() => evaluatePasswordStrength(password), [password]);

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setLoading(true);
        setError("");
        setSuccess("");

        if (turnstileSiteKey && !turnstileToken) {
            setError("Please complete the verification check to continue.");
            setLoading(false);
            return;
        }

        try {
            const res = await fetch("/api/auth/register", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    name: name.trim(),
                    email: email.trim(),
                    password,
                    turnstileToken,
                }),
            });

            const data = await res.json();

            if (res.ok) {
                setSuccess(
                    data.message ||
                        "Registration successful! Check your inbox to verify your email address."
                );
                setName("");
                setEmail("");
                setPassword("");
            } else {
                setError(data.error || "An error occurred during registration.");
            }
        } catch {
            setError("An unexpected error occurred. Please try again.");
        } finally {
            setLoading(false);
        }
    };

    return (
        <AuthSplitLayout
            eyebrow="Contributor Sign Up"
            title={t("registerTitle")}
            subtitle={t("registerSub")}
        >
            {error && (
                <div
                    role="alert"
                    className="mb-5 p-3.5 rounded-xl bg-destructive/10 border border-destructive/30 flex items-center gap-3 text-destructive"
                >
                    <AlertCircle className="w-5 h-5 shrink-0" />
                    <p className="text-sm font-medium">{error}</p>
                </div>
            )}

            {success && (
                <div
                    role="status"
                    className="mb-5 p-4 rounded-xl bg-emerald-500/10 border border-emerald-600/30 space-y-2 text-emerald-800 dark:text-emerald-300"
                >
                    <div className="flex items-start gap-3">
                        <UserPlus className="w-5 h-5 shrink-0 mt-0.5" />
                        <p className="text-sm font-medium leading-snug">{success}</p>
                    </div>
                    <div className="pl-8">
                        <Link
                            href="/login"
                            className="inline-flex text-xs font-bold underline underline-offset-4"
                        >
                            Proceed to Sign In &rarr;
                        </Link>
                    </div>
                </div>
            )}

            <form onSubmit={handleSubmit} className="space-y-4">
                <div>
                    <label
                        className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1.5"
                        htmlFor="name"
                    >
                        {t("fullNameLabel")}
                    </label>
                    <div className="relative">
                        <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none text-muted-foreground">
                            <User className="w-4 h-4" aria-hidden="true" />
                        </div>
                        <Input
                            id="name"
                            name="name"
                            type="text"
                            autoComplete="name"
                            enterKeyHint="next"
                            value={name}
                            onChange={(e) => setName(e.target.value)}
                            className="pl-10 h-11 rounded-xl text-sm bg-background border-border"
                            placeholder="Kasun Perera"
                            required
                            disabled={loading || !!success}
                        />
                    </div>
                </div>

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
                            disabled={loading || !!success}
                        />
                    </div>
                </div>

                <div>
                    <label
                        className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1.5"
                        htmlFor="password"
                    >
                        {t("passwordLabel")}
                    </label>
                    <div className="relative">
                        <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none text-muted-foreground">
                            <Lock className="w-4 h-4" aria-hidden="true" />
                        </div>
                        <Input
                            id="password"
                            name="password"
                            type={showPassword ? "text" : "password"}
                            autoComplete="new-password"
                            enterKeyHint="done"
                            value={password}
                            onChange={(e) => setPassword(e.target.value)}
                            className="pl-10 pr-11 h-11 rounded-xl text-sm bg-background border-border"
                            placeholder="Min. 8 characters"
                            required
                            disabled={loading || !!success}
                            minLength={8}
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

                    {password.length > 0 && (
                        <div className="mt-2.5 space-y-1.5">
                            <div className="grid grid-cols-4 gap-1.5">
                                {[1, 2, 3, 4].map((step) => (
                                    <div
                                        key={step}
                                        className={cn(
                                            "h-1.5 rounded-full transition-colors",
                                            step <= strength.score ? strength.barColor : "bg-muted"
                                        )}
                                    />
                                ))}
                            </div>
                            <div className="flex items-center justify-between text-[11px] text-muted-foreground">
                                <span className="flex items-center gap-3">
                                    <span
                                        className={cn(
                                            "inline-flex items-center gap-1",
                                            strength.hasLength && "text-emerald-600 dark:text-emerald-400 font-medium"
                                        )}
                                    >
                                        <Check className="w-3 h-3" /> 8+ chars
                                    </span>
                                    <span
                                        className={cn(
                                            "inline-flex items-center gap-1",
                                            strength.hasNumber && "text-emerald-600 dark:text-emerald-400 font-medium"
                                        )}
                                    >
                                        <Check className="w-3 h-3" /> Number
                                    </span>
                                </span>
                                <span className="font-semibold">{strength.label}</span>
                            </div>
                        </div>
                    )}
                </div>

                {turnstileSiteKey && (
                    <div className="flex justify-center py-1">
                        <Turnstile
                            siteKey={turnstileSiteKey}
                            onSuccess={(token) => setTurnstileToken(token)}
                            onExpire={() => setTurnstileToken(null)}
                            onError={() => setError("Verification error. Please try again.")}
                        />
                    </div>
                )}

                <Button
                    type="submit"
                    disabled={loading || !!success}
                    className="w-full h-11 mt-2 rounded-xl text-sm font-bold shadow-sm"
                    size="lg"
                >
                    {loading ? t("creatingAccount") : t("registerLink")}
                </Button>
            </form>

            <div className="mt-6 pt-5 border-t border-border/80 text-center text-sm text-muted-foreground">
                {t("haveAccount")}{" "}
                <Link href="/login" className="text-primary hover:underline font-semibold">
                    {t("signIn")}
                </Link>
            </div>
        </AuthSplitLayout>
    );
}
