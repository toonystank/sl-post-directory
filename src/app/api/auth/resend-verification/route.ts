import { NextResponse } from "next/server";
import crypto from "node:crypto";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { verifySameOrigin } from "@/lib/csrf";
import { resendVerificationSchema } from "@/lib/validations";
import { checkRateLimit, rateLimitHeaders, rateLimiters } from "@/lib/rate-limiter";
import { sendVerificationEmail } from "@/lib/email";

const NEUTRAL_RESPONSE =
    "If an unverified account exists for that email, a fresh verification link has been sent.";

export async function POST(req: Request) {
    try {
        const csrf = verifySameOrigin(req);
        if (!csrf.ok) {
            return NextResponse.json(
                { error: csrf.error },
                { status: 403, headers: { "Cache-Control": "no-store" } }
            );
        }

        const rateLimit = await checkRateLimit(req, rateLimiters.resendVerification);
        if (rateLimit.isRateLimited) {
            return NextResponse.json(
                { error: "Too many verification email requests. Please wait an hour and try again." },
                { status: 429, headers: { ...rateLimitHeaders(rateLimit), "Cache-Control": "no-store" } }
            );
        }

        if (!hasDatabaseUrl) {
            return NextResponse.json(
                { error: "Verification service is temporarily unavailable." },
                { status: 503, headers: { "Cache-Control": "no-store" } }
            );
        }

        const body = await req.json();
        const parsed = resendVerificationSchema.safeParse(body);
        if (!parsed.success) {
            return NextResponse.json(
                { error: parsed.error.issues[0]?.message || "Please enter a valid email address" },
                { status: 400, headers: { "Cache-Control": "no-store" } }
            );
        }

        const email = parsed.data.email.trim().toLowerCase();
        const user = await prisma.user.findFirst({
            where: { email: { equals: email, mode: "insensitive" } },
            select: { id: true, name: true, email: true, emailVerified: true, status: true },
        });

        if (user && !user.emailVerified && user.status === "ACTIVE") {
            const verificationToken = crypto.randomBytes(32).toString("hex");
            await prisma.user.update({
                where: { id: user.id },
                data: { verificationToken },
            });
            await sendVerificationEmail(user.email, user.name, verificationToken);
        }

        return NextResponse.json(
            { success: true, message: NEUTRAL_RESPONSE },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("Resend Verification Error:", error);
        return NextResponse.json(
            { error: "Internal Server Error" },
            { status: 500, headers: { "Cache-Control": "no-store" } }
        );
    }
}
