import { NextRequest, NextResponse } from "next/server";
import { verifySameOrigin } from "@/lib/csrf";
import { checkRateLimit, rateLimitHeaders, rateLimiters } from "@/lib/rate-limiter";
import { extractUpuFormState } from "@/lib/tracking/parsers";
import { signUpuFormSession } from "@/lib/tracking/session-token";
import type { UpuCaptchaApiResponse } from "@/lib/tracking/types";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

const UPU_SEARCH_URL = "https://globaltracktrace.ptc.post/gtt.web/Search.aspx";
const MAX_UPSTREAM_HTML_BYTES = 512_000;
const BROWSER_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";

function extractCookieHeader(headers: Headers): string | undefined {
    const setCookies =
        typeof headers.getSetCookie === "function"
            ? headers.getSetCookie()
            : headers.get("set-cookie")
                ? [headers.get("set-cookie") as string]
                : [];
    const joined = setCookies
        .map((c) => c.split(";")[0]?.trim())
        .filter(Boolean)
        .join("; ");
    return joined || undefined;
}

export async function GET(req: NextRequest): Promise<NextResponse<UpuCaptchaApiResponse>> {
    const csrf = verifySameOrigin(req);
    if (!csrf.ok) {
        return NextResponse.json(
            { success: false, error: csrf.error },
            { status: 403, headers: { "Cache-Control": "no-store" } }
        );
    }

    const rl = await checkRateLimit(req, rateLimiters.tracking);
    const headers = {
        ...rateLimitHeaders(rl),
        "Cache-Control": "no-store, no-cache, must-revalidate",
    };

    if (rl.isRateLimited) {
        return NextResponse.json(
            { success: false, error: "Too many CAPTCHA requests. Please wait a moment." },
            { status: 429, headers }
        );
    }

    try {
        const res = await fetch(UPU_SEARCH_URL, {
            method: "GET",
            headers: {
                "User-Agent": BROWSER_UA,
                Accept: "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                "Accept-Language": "en-US,en;q=0.9",
                Referer: "https://globaltracktrace.ptc.post/gtt.web/",
            },
            cache: "no-store",
            redirect: "error",
            signal: AbortSignal.timeout(12000),
        });

        if (!res.ok) {
            throw new Error(`UPU GTT page returned HTTP ${res.status}`);
        }

        const html = (await res.text()).slice(0, MAX_UPSTREAM_HTML_BYTES);
        const extracted = extractUpuFormState(html);
        if (!extracted) {
            throw new Error("UPU server did not return a valid CAPTCHA challenge");
        }

        const cookieHeader = extractCookieHeader(res.headers);
        const token = signUpuFormSession({
            viewState: extracted.viewState,
            viewStateGenerator: extracted.viewStateGenerator,
            eventValidation: extracted.eventValidation,
            captchaEncCode: extracted.captchaEncCode,
            ...(cookieHeader ? { cookieHeader } : {}),
        });

        if (!token) {
            throw new Error("Could not sign UPU tracking session");
        }

        return NextResponse.json(
            { success: true, image: extracted.captchaImage, token },
            { status: 200, headers }
        );
    } catch (err) {
        console.error("UPU captcha fetch error:", err);
        return NextResponse.json(
            {
                success: false,
                error: "Unable to load UPU Global Track & Trace security code right now. Please retry.",
            },
            { status: 502, headers }
        );
    }
}
