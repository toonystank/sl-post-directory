import { NextResponse } from "next/server";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

const COD_PROBE_URL = "https://bepost.lk/p/Search/New_serch_barcode.php";
const SLP_PROBE_URL = "https://slpmail.slpost.gov.lk/track/";
const UPU_PROBE_URL = "https://globaltracktrace.ptc.post/gtt.web/Search.aspx";
const PROBE_TIMEOUT_MS = 4000;
const SLOW_THRESHOLD_MS = 2500;
const CACHE_TTL_MS = 60_000;

export interface UpstreamProbeResult {
    ok: boolean;
    slow: boolean;
    latencyMs: number | null;
}

export interface TrackingHealthPayload {
    cod: UpstreamProbeResult;
    slp: UpstreamProbeResult;
    upu: UpstreamProbeResult;
    checkedAt: string;
}

let healthCache: { data: TrackingHealthPayload; expiresAt: number } | null = null;

async function probeEndpoint(url: string): Promise<UpstreamProbeResult> {
    const start = Date.now();
    try {
        let res = await fetch(url, {
            method: "HEAD",
            cache: "no-store",
            signal: AbortSignal.timeout(PROBE_TIMEOUT_MS),
        });
        if (res.status === 405 || res.status === 501) {
            res = await fetch(url, {
                method: "GET",
                cache: "no-store",
                signal: AbortSignal.timeout(PROBE_TIMEOUT_MS),
            });
        }
        const latencyMs = Date.now() - start;
        const ok = res.status >= 200 && res.status < 500;
        return {
            ok,
            slow: ok && latencyMs > SLOW_THRESHOLD_MS,
            latencyMs,
        };
    } catch {
        return {
            ok: false,
            slow: false,
            latencyMs: null,
        };
    }
}

export async function GET(): Promise<NextResponse<TrackingHealthPayload>> {
    if (healthCache && Date.now() < healthCache.expiresAt) {
        return NextResponse.json(healthCache.data, {
            status: 200,
            headers: { "Cache-Control": "public, max-age=30, s-maxage=60" },
        });
    }

    const [cod, slp, upu] = await Promise.all([
        probeEndpoint(COD_PROBE_URL),
        probeEndpoint(SLP_PROBE_URL),
        probeEndpoint(UPU_PROBE_URL),
    ]);

    const payload: TrackingHealthPayload = {
        cod,
        slp,
        upu,
        checkedAt: new Date().toISOString(),
    };

    healthCache = {
        data: payload,
        expiresAt: Date.now() + CACHE_TTL_MS,
    };

    return NextResponse.json(payload, {
        status: 200,
        headers: { "Cache-Control": "public, max-age=30, s-maxage=60" },
    });
}
