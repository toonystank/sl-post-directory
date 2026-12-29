"use client";

import { useState, Suspense } from "react";
import { useSearchParams } from "next/navigation";
import { Lock, AlertCircle, CheckCircle2, Eye, EyeOff } from "lucide-react";
import { Link, useRouter } from "@/navigation";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import AuthSplitLayout from "@/components/auth/AuthSplitLayout";

function ResetPasswordForm() {
    const searchParams = useSearchParams();
    const router = useRouter();
    const token = searchParams.get("token") || "";

    const [newPassword, setNewPassword] = useState("");
    const [confirmPassword, setConfirmPassword] = useState("");
    const [showPassword, setShowPassword] = useState(false);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");
    const [done, setDone] = useState(false);

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setError("");

        if (!token) {
            setError("Missing reset token. Please request a fresh password reset link.");
            return;
        }
        if (newPassword.length < 8) {
            setError("Password must be at least 8 characters long.");
            return;
        }
        if (newPassword !== confirmPassword) {
            setError("Passwords do not match.");
            return;
        }

        setLoading(true);
        try {
            const res = await fetch("/api/auth/reset-password", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ token, newPassword }),
            });
            const data = await res.json();
            if (res.ok) {
                setDone(true);
                setTimeout(() => {
                    router.push("/login?reset=true");
                }, 1500);
            } else {
                setError(data.error || "Unable to reset password.");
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
            title="Choose a new password"
            subtitle="For your security, resetting your password will sign out all active Web and Android sessions."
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

            {done ? (
                <div className="space-y-4">
                    <div className="p-4 rounded-xl bg-emerald-500/10 border border-emerald-600/30 flex items-start gap-3 text-emerald-800 dark:text-emerald-300">
                        <CheckCircle2 className="w-5 h-5 shrink-0 mt-0.5" />
                        <p className="text-sm font-medium">
                            Your password has been updated! Redirecting you to Sign In...
                        </p>
                    </div>
                    <Button asChild className="w-full h-11 rounded-xl font-bold">
                        <Link href="/login?reset=true">Continue to Sign In</Link>
                    </Button>
                </div>
            ) : !token ? (
                <div className="space-y-4">
                    <p className="text-sm text-muted-foreground">
                        This reset link is missing a valid token. Please request a new password
                        recovery email.
                    </p>
                    <Button asChild className="w-full h-11 rounded-xl font-bold">
                        <Link href="/forgot-password">Request New Reset Link</Link>
                    </Button>
                </div>
            ) : (
                <form onSubmit={handleSubmit} className="space-y-4">
                    <div>
                        <label
                            className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1.5"
                            htmlFor="new-password"
                        >
                            New Password
                        </label>
                        <div className="relative">
                            <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none text-muted-foreground">
                                <Lock className="w-4 h-4" />
                            </div>
                            <Input
                                id="new-password"
                                type={showPassword ? "text" : "password"}
                                autoComplete="new-password"
                                value={newPassword}
                                onChange={(e) => setNewPassword(e.target.value)}
                                className="pl-10 pr-11 h-11 rounded-xl text-sm bg-background border-border"
                                placeholder="Minimum 8 characters"
                                required
                                minLength={8}
                            />
                            <button
                                type="button"
                                onClick={() => setShowPassword((p) => !p)}
                                className="absolute inset-y-0 right-0 flex w-11 items-center justify-center text-muted-foreground hover:text-foreground"
                                aria-label={showPassword ? "Hide password" : "Show password"}
                            >
                                {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                            </button>
                        </div>
                    </div>

                    <div>
                        <label
                            className="block text-xs font-semibold uppercase tracking-wider text-muted-foreground mb-1.5"
                            htmlFor="confirm-password"
                        >
                            Confirm Password
                        </label>
                        <div className="relative">
                            <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none text-muted-foreground">
                                <Lock className="w-4 h-4" />
                            </div>
                            <Input
                                id="confirm-password"
                                type={showPassword ? "text" : "password"}
                                autoComplete="new-password"
                                value={confirmPassword}
                                onChange={(e) => setConfirmPassword(e.target.value)}
                                className="pl-10 h-11 rounded-xl text-sm bg-background border-border"
                                placeholder="Re-enter new password"
                                required
                                minLength={8}
                            />
                        </div>
                    </div>

                    <Button
                        type="submit"
                        disabled={loading}
                        className="w-full h-11 rounded-xl text-sm font-bold shadow-sm"
                        size="lg"
                    >
                        {loading ? "Updating password..." : "Update Password"}
                    </Button>
                </form>
            )}
        </AuthSplitLayout>
    );
}

export default function ResetPasswordPage() {
    return (
        <Suspense
            fallback={
                <div className="min-h-dvh flex items-center justify-center bg-background font-mono text-sm text-muted-foreground">
                    Loading...
                </div>
            }
        >
            <ResetPasswordForm />
        </Suspense>
    );
}
