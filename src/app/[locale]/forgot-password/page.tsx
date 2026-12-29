"use client";

import { useState } from "react";
import { Mail, AlertCircle, CheckCircle2, ArrowLeft } from "lucide-react";
import { Link } from "@/navigation";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import AuthSplitLayout from "@/components/auth/AuthSplitLayout";
import { Turnstile } from "@marsidev/react-turnstile";

export default function ForgotPasswordPage() {
    const [email, setEmail] = useState("");
    const [turnstileToken, setTurnstileToken] = useState<string | null>(null);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");
    const [submittedMessage, setSubmittedMessage] = useState("");

    const turnstileSiteKey = process.env.NEXT_PUBLIC_TURNSTILE_SITE_KEY;

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setLoading(true);
        setError("");

        if (turnstileSiteKey && !turnstileToken) {
            setError("Please complete the verification check.");
            setLoading(false);
            return;
        }

        try {
            const res = await fetch("/api/auth/forgot-password", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ email: email.trim(), turnstileToken }),
            });
            const data = await res.json();
            if (res.ok) {
                setSubmittedMessage(
                    data.message ||
                        "If an active account exists for that email, a password reset link has been sent."
                );
            } else {
                setError(data.error || "Unable to process password reset request.");
            }
        } catch {
            setError("Network error. Please try again.");
        } finally {
            setLoading(false);
        }
    };

    return (
        <AuthSplitLayout
            eyebrow="Account Recovery"
            title="Reset your password"
            subtitle="Enter your email address and we will send you a secure one-time link to set a new password."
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

            {submittedMessage ? (
                <div className="space-y-5">
                    <div className="p-4 rounded-xl bg-emerald-500/10 border border-emerald-600/30 flex items-start gap-3 text-emerald-800 dark:text-emerald-300">
                        <CheckCircle2 className="w-5 h-5 shrink-0 mt-0.5" />
                        <div className="text-sm leading-relaxed">
                            <p className="font-semibold">Check your email</p>
                            <p className="mt-1 opacity-90">{submittedMessage}</p>
                        </div>
                    </div>
                    <Button asChild variant="outline" className="w-full h-11 rounded-xl font-semibold">
                        <Link href="/login">
                            <ArrowLeft className="w-4 h-4 mr-2" />
                            Back to Sign In
                        </Link>
                    </Button>
                </div>
            ) : (
                <form onSubmit={handleSubmit} className="space-y-4">
                    <div>
                        <label
                            className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1.5"
                            htmlFor="reset-email"
                        >
                            Email Address
                        </label>
                        <div className="relative">
                            <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none text-muted-foreground">
                                <Mail className="w-4 h-4" aria-hidden="true" />
                            </div>
                            <Input
                                id="reset-email"
                                type="email"
                                autoComplete="email"
                                value={email}
                                onChange={(e) => setEmail(e.target.value)}
                                className="pl-10 h-11 rounded-xl text-sm bg-background border-border"
                                placeholder="you@example.com"
                                required
                            />
                        </div>
                    </div>

                    {turnstileSiteKey && (
                        <div className="flex justify-center py-1">
                            <Turnstile
                                siteKey={turnstileSiteKey}
                                onSuccess={(t) => setTurnstileToken(t)}
                                onExpire={() => setTurnstileToken(null)}
                                onError={() => setError("Verification error. Please try again.")}
                            />
                        </div>
                    )}

                    <Button
                        type="submit"
                        disabled={loading}
                        className="w-full h-11 rounded-xl text-sm font-bold shadow-sm"
                        size="lg"
                    >
                        {loading ? "Sending link..." : "Send Reset Link"}
                    </Button>

                    <div className="pt-4 border-t border-border/80 text-center">
                        <Link
                            href="/login"
                            className="inline-flex items-center gap-1.5 text-sm font-semibold text-muted-foreground hover:text-foreground"
                        >
                            <ArrowLeft className="w-4 h-4" />
                            <span>Back to Sign In</span>
                        </Link>
                    </div>
                </form>
            )}
        </AuthSplitLayout>
    );
}
