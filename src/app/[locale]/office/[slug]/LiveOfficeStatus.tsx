"use client";

import { useSyncExternalStore } from "react";
import { useLocale, useTranslations } from "next-intl";
import StatusDot from "@/components/brand/StatusDot";
import { getPostOfficeStatus } from "@/lib/holidays";

const listeners = new Set<() => void>();
let intervalId: ReturnType<typeof setInterval> | null = null;

function subscribeToMinuteTick(listener: () => void): () => void {
    listeners.add(listener);
    if (!intervalId && typeof window !== "undefined") {
        intervalId = setInterval(() => {
            for (const fn of listeners) fn();
        }, 60_000);
    }
    return () => {
        listeners.delete(listener);
        if (listeners.size === 0 && intervalId) {
            clearInterval(intervalId);
            intervalId = null;
        }
    };
}

function getMinuteBucketSnapshot(): number {
    return Math.floor(Date.now() / 60_000);
}

function getServerSnapshot(): null {
    return null;
}

interface LiveOfficeStatusProps {
    is24Hour: boolean;
    operatingHours?: string | null;
}

/**
 * Evaluates current Asia/Colombo open/closed/holiday status on the client so
 * ISR-cached office pages stay deterministic across revalidations while users
 * always see the accurate live status.
 */
export default function LiveOfficeStatus({ is24Hour, operatingHours }: LiveOfficeStatusProps) {
    const locale = useLocale();
    const tStatus = useTranslations("Status");
    const tOffice = useTranslations("Office");
    const minuteBucket = useSyncExternalStore(
        subscribeToMinuteTick,
        getMinuteBucketSnapshot,
        getServerSnapshot
    );

    if (minuteBucket === null) {
        return (
            <span className="inline-flex items-center gap-1.5 text-sm font-semibold text-muted-foreground whitespace-nowrap">
                <span className="inline-block w-2.5 h-2.5 rounded-full bg-muted-foreground/40" aria-hidden="true" />
                {tOffice("workingHours")}
            </span>
        );
    }

    const currentStatus = getPostOfficeStatus(
        locale,
        is24Hour,
        operatingHours,
        new Date(minuteBucket * 60_000)
    );
    const statusLabel =
        currentStatus.status === "holiday"
            ? tStatus("holiday")
            : tStatus(currentStatus.label);

    return <StatusDot status={currentStatus.status} label={statusLabel} variant="strip" />;
}
