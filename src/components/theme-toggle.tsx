"use client";

import * as React from "react";
import { Moon, Sun } from "lucide-react";
import { useTheme } from "next-themes";

import { Button } from "@/components/ui/button";

import { cn } from "@/lib/utils";

export function ThemeToggle({ tone = "default" }: { tone?: "default" | "dark" }) {
    const { resolvedTheme, setTheme } = useTheme();
    const [mounted, setMounted] = React.useState(false);

    React.useEffect(() => {
        setMounted(true);
    }, []);

    const isDark = mounted && resolvedTheme === "dark";

    const handleToggle = () => {
        const target = resolvedTheme === "dark" ? "light" : "dark";
        const systemScheme =
            typeof window !== "undefined" &&
            window.matchMedia("(prefers-color-scheme: dark)").matches
                ? "dark"
                : "light";
        // If the target scheme matches the current OS preference, revert to "system"
        // so future OS schedule transitions aren't invisibly pinned.
        setTheme(target === systemScheme ? "system" : target);
    };

    return (
        <Button
            type="button"
            variant="outline"
            size="icon"
            data-testid="theme-toggle"
            aria-label={isDark ? "Switch to light theme" : "Switch to dark theme"}
            title={isDark ? "Switch to light theme" : "Switch to dark theme"}
            className={cn(
                "overflow-hidden relative shrink-0",
                tone === "dark"
                    ? "h-9 w-9 rounded-xl border border-white/15 bg-white/[0.06] text-white hover:bg-white/15 hover:text-white"
                    : "border-2 border-foreground bg-card hover:bg-secondary/35 rounded-full size-8 shadow-[0_1px_0_0_hsl(var(--foreground))]"
            )}
            onClick={handleToggle}
        >
            <Sun className={cn("h-4 w-4 transition-all duration-300 rotate-0 scale-100 dark:-rotate-180 dark:scale-0", tone === "dark" ? "text-[#F5B700]" : "text-foreground")} />
            <Moon className={cn("absolute h-4 w-4 transition-all duration-300 rotate-180 scale-0 dark:rotate-0 dark:scale-100", tone === "dark" ? "text-[#F5B700]" : "text-secondary")} />
            <span className="sr-only">
                {isDark ? "Switch to light theme" : "Switch to dark theme"}
            </span>
        </Button>
    );
}
