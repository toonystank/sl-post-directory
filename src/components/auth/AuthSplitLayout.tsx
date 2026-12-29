"use client";

import type { ReactNode } from "react";
import { ArrowLeft, ShieldCheck, Smartphone, MapPin, Building2 } from "lucide-react";
import { Link } from "@/navigation";
import StampLogo from "@/components/brand/StampLogo";
import { ThemeToggle } from "@/components/theme-toggle";

interface AuthSplitLayoutProps {
    children: ReactNode;
    eyebrow?: string;
    title: string;
    subtitle: string;
}

export default function AuthSplitLayout({
    children,
    eyebrow = "Lanka Post Account",
    title,
    subtitle,
}: AuthSplitLayoutProps) {
    return (
        <div className="min-h-dvh flex flex-col lg:grid lg:grid-cols-[440px_1fr] bg-[#FBF7EF] dark:bg-[#14110E] text-foreground">
            {/* Desktop Left Brand Rail — Style 1 Postal Control Desk */}
            <aside className="hidden lg:flex flex-col justify-between bg-[#1E1915] text-[#FBF7EF] p-9 relative overflow-hidden border-r border-[#332B24]">
                <div
                    className="airmail-stripe absolute top-0 inset-x-0 h-1.5 opacity-95"
                    aria-hidden="true"
                />
                <div
                    className="pointer-events-none absolute -bottom-24 -right-24 h-72 w-72 rounded-full bg-[#B4161B]/15 blur-3xl"
                    aria-hidden="true"
                />
                <div
                    className="pointer-events-none absolute top-32 -left-20 h-56 w-56 rounded-full bg-[#F5B700]/10 blur-3xl"
                    aria-hidden="true"
                />

                <div className="relative z-10">
                    <Link
                        href="/"
                        className="inline-flex items-center gap-3 text-sm font-medium text-[#E5DBC9]/80 hover:text-white transition-colors"
                    >
                        <ArrowLeft className="h-4 w-4" aria-hidden="true" />
                        <span>Back to Directory</span>
                    </Link>

                    <div className="mt-10 flex items-center gap-3.5">
                        <div className="h-11 w-11 rounded-xl bg-[#B4161B] flex items-center justify-center shadow-md ring-1 ring-white/10">
                            <StampLogo size={26} />
                        </div>
                        <div>
                            <p className="font-heading text-xl font-extrabold tracking-tight text-white">
                                Lanka Post Directory
                            </p>
                            <p className="font-mono text-[11px] uppercase tracking-widest text-[#F5B700]">
                                Sri Lanka Postal Network
                            </p>
                        </div>
                    </div>

                    <div className="mt-10 space-y-3">
                        <h2 className="font-heading text-3xl font-extrabold leading-tight text-white">
                            One account across Web &amp; Android.
                        </h2>
                        <p className="text-sm leading-relaxed text-[#CFC4B4]">
                            Save post offices and villages, submit verified updates, track moderation
                            progress, and manage connected devices from one secure postal desk.
                        </p>
                    </div>

                    <div className="mt-8 grid grid-cols-2 gap-3">
                        <div className="rounded-xl border border-white/10 bg-white/[0.04] p-3.5">
                            <div className="flex items-center gap-2 text-[#F5B700]">
                                <Building2 className="h-4 w-4" aria-hidden="true" />
                                <span className="font-mono text-[10px] uppercase tracking-wider">
                                    Offices
                                </span>
                            </div>
                            <p className="mt-1.5 font-heading text-2xl font-extrabold text-white">
                                4,049
                            </p>
                            <p className="text-[11px] text-[#BFB3A2]">Post &amp; Sub Post Offices</p>
                        </div>
                        <div className="rounded-xl border border-white/10 bg-white/[0.04] p-3.5">
                            <div className="flex items-center gap-2 text-[#F5B700]">
                                <MapPin className="h-4 w-4" aria-hidden="true" />
                                <span className="font-mono text-[10px] uppercase tracking-wider">
                                    Villages
                                </span>
                            </div>
                            <p className="mt-1.5 font-heading text-2xl font-extrabold text-white">
                                66,533
                            </p>
                            <p className="text-[11px] text-[#BFB3A2]">GN, DS &amp; Localities</p>
                        </div>
                    </div>
                </div>

                <div className="relative z-10 space-y-2.5 border-t border-white/10 pt-6 text-xs text-[#CFC4B4]">
                    <div className="flex items-center gap-2.5">
                        <ShieldCheck className="h-4 w-4 text-emerald-400 shrink-0" aria-hidden="true" />
                        <span>TOTP Two-Factor Authentication &amp; revocable sessions</span>
                    </div>
                    <div className="flex items-center gap-2.5">
                        <Smartphone className="h-4 w-4 text-[#F5B700] shrink-0" aria-hidden="true" />
                        <span>Synced bookmarks &amp; staff tools with the Android app</span>
                    </div>
                </div>
            </aside>

            {/* Right / Mobile Form Workspace */}
            <div className="flex-1 flex flex-col min-h-dvh">
                <header className="flex items-center justify-between px-4 sm:px-8 h-14 border-b border-border/80 bg-card/80 backdrop-blur-sm pt-safe lg:border-b-0 lg:bg-transparent">
                    <Link
                        href="/"
                        className="inline-flex min-h-[40px] items-center gap-2 text-sm font-semibold text-muted-foreground hover:text-foreground lg:invisible"
                    >
                        <ArrowLeft className="h-4 w-4" aria-hidden="true" />
                        <span>Directory</span>
                    </Link>
                    <div className="lg:hidden">
                        <StampLogo size={28} />
                    </div>
                    <div className="flex items-center gap-2">
                        <ThemeToggle />
                    </div>
                </header>

                <main className="flex-1 flex items-center justify-center p-4 sm:p-8">
                    <div className="w-full max-w-[440px] rounded-2xl border border-border bg-card shadow-[0_8px_30px_-10px_rgba(26,23,20,0.12)] overflow-hidden">
                        <div className="airmail-stripe h-1.5 w-full" aria-hidden="true" />
                        <div className="p-6 sm:p-8">
                            <div className="mb-6">
                                <span className="inline-flex items-center rounded-full border border-primary/20 bg-primary/8 px-2.5 py-0.5 font-mono text-[10px] font-bold uppercase tracking-wider text-primary">
                                    {eyebrow}
                                </span>
                                <h1 className="font-heading text-2xl sm:text-3xl font-extrabold tracking-tight text-foreground mt-3">
                                    {title}
                                </h1>
                                <p className="text-sm text-muted-foreground mt-1.5 leading-relaxed">
                                    {subtitle}
                                </p>
                            </div>
                            {children}
                        </div>
                    </div>
                </main>
            </div>
        </div>
    );
}
