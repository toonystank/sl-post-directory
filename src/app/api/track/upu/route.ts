import { NextRequest, NextResponse } from "next/server";
import { z } from "zod";
import { verifySameOrigin } from "@/lib/csrf";
import { checkRateLimit, rateLimitHeaders, rateLimiters } from "@/lib/rate-limiter";
import { VALID_BARCODE_REGEX } from "@/lib/tracking/classifier";
import { parseUpuHtml } from "@/lib/tracking/parsers";
import {
    consumeUpuFormSession,
    signUpuFormSession,
} from "@/lib/tracking/session-token";
import type { UpuTrackApiResponse } from "@/lib/tracking/types";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

const UPU_SEARCH_URL = "https://globaltracktrace.ptc.post/gtt.web/Search.aspx";
const MAX_UPSTREAM_HTML_BYTES = 512_000;
const BROWSER_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";

const upuTrackSchema = z.object({
    barcode: z.string().trim().toUpperCase().regex(VALID_BARCODE_REGEX, "Invalid barcode format"),
    captcha: z.string().trim().min(1, "Security code is required").max(20, "Invalid security code"),
    token: z.string().trim().min(10, "Session token is required").max(32_000, "Invalid session token"),
});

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

export async function POST(req: NextRequest): Promise<NextResponse<UpuTrackApiResponse>> {
    const csrf = verifySameOrigin(req);
    if (!csrf.ok) {
        return NextResponse.json(
            { success: false, status: "error", error: csrf.error },
            { status: 403, headers: { "Cache-Control": "no-store" } }
        );
    }

    const rl = await checkRateLimit(req, rateLimiters.tracking);
    const headers = {
        ...rateLimitHeaders(rl),
        "Cache-Control": "no-store",
    };

    if (rl.isRateLimited) {
        return NextResponse.json(
            {
                success: false,
                status: "error",
                error: "Too many tracking requests. Please wait a moment.",
            },
            { status: 429, headers }
        );
    }

    let body: unknown;
    try {
        body = await req.json();
    } catch {
        return NextResponse.json(
            { success: false, status: "error", error: "Invalid JSON body" },
            { status: 400, headers }
        );
    }

    const parsed = upuTrackSchema.safeParse(body);
    if (!parsed.success) {
        return NextResponse.json(
            {
                success: false,
                status: "error",
                error: parsed.error.issues[0]?.message || "Invalid tracking request",
            },
            { status: 400, headers }
        );
    }

    const { barcode, captcha, token } = parsed.data;
    const session = await consumeUpuFormSession(token);
    if (!session) {
        return NextResponse.json(
            {
                success: false,
                status: "invalid_captcha",
                error: "Security code expired. Please refresh and try again.",
            },
            { status: 400, headers }
        );
    }

    try {
        const params = new URLSearchParams({
            __LASTFOCUS: "",
            __EVENTTARGET: "",
            __EVENTARGUMENT: "",
            __VIEWSTATE: session.viewState,
            __VIEWSTATEGENERATOR: session.viewStateGenerator,
            __EVENTVALIDATION: session.eventValidation,
            txtCaptchaCode: captcha,
            txtCaptchaEncCode: session.captchaEncCode,
            txtItemID: barcode,
            btnSearch: "Search",
        });

        const res = await fetch(UPU_SEARCH_URL, {
            method: "POST",
            headers: {
                "User-Agent": BROWSER_UA,
                "Content-Type": "application/x-www-form-urlencoded",
                Accept: "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                "Accept-Language": "en-US,en;q=0.9",
                Origin: "https://globaltracktrace.ptc.post",
                Referer: UPU_SEARCH_URL,
                ...(session.cookieHeader ? { Cookie: session.cookieHeader } : {}),
            },
            body: params.toString(),
            cache: "no-store",
            redirect: "error",
            signal: AbortSignal.timeout(15000),
        });

        if (!res.ok) {
            throw new Error(`UPU GTT track endpoint returned HTTP ${res.status}`);
        }

        const html = (await res.text()).slice(0, MAX_UPSTREAM_HTML_BYTES);
        const result = parseUpuHtml(html, barcode);

        // Sign the fresh CAPTCHA returned inside Search.aspx so the client can retry or
        // advance a batch queue immediately without an extra round-trip
        let nextCaptcha: { image: string; token: string } | undefined;
        if (result.nextFormState) {
            const nextCookie = extractCookieHeader(res.headers) || session.cookieHeader;
            const nextToken = signUpuFormSession({
                viewState: result.nextFormState.viewState,
                viewStateGenerator: result.nextFormState.viewStateGenerator,
                eventValidation: result.nextFormState.eventValidation,
                captchaEncCode: result.nextFormState.captchaEncCode,
                ...(nextCookie ? { cookieHeader: nextCookie } : {}),
            });
            if (nextToken) {
                nextCaptcha = {
                    image: result.nextFormState.captchaImage,
                    token: nextToken,
                };
            }
        }

        if (result.status === "invalid_captcha") {
            return NextResponse.json(
                {
                    success: false,
                    status: "invalid_captcha",
                    error: "Incorrect security code. Please try the new code.",
                    ...(nextCaptcha ? { nextCaptcha } : {}),
                },
                { status: 400, headers }
            );
        }

        if (result.status === "not_found" || !result.result) {
            return NextResponse.json(
                {
                    success: true,
                    status: "not_found",
                    ...(result.warningMessage ? { warningMessage: result.warningMessage } : {}),
                    ...(nextCaptcha ? { nextCaptcha } : {}),
                },
                { status: 200, headers }
            );
        }

        return NextResponse.json(
            {
                success: true,
                status: "ok",
                result: result.result,
                ...(nextCaptcha ? { nextCaptcha } : {}),
            },
            { status: 200, headers }
        );
    } catch (err) {
        console.error("UPU tracking API error:", err);
        return NextResponse.json(
            {
                success: false,
                status: "error",
                error: "Unable to reach UPU Global Track & Trace server right now. Please try again.",
            },
            { status: 502, headers }
        );
    }
}
