import { NextResponse } from "next/server";
import bcrypt from "bcrypt";
import crypto from "node:crypto";
import { hasDatabaseUrl, prisma } from "@/lib/prisma";
import { sendVerificationEmail } from "@/lib/email";
import { mobileRegisterSchema } from "@/lib/validations";
import { checkRateLimit, rateLimitHeaders, rateLimiters } from "@/lib/rate-limiter";

const NEUTRAL_MESSAGE = "If this email is available, a verification email has been sent.";

export async function POST(req: Request) {
    try {
        const rateLimit = await checkRateLimit(req, rateLimiters.register);
        if (rateLimit.isRateLimited) {
            return NextResponse.json(
                { error: "Too many registration attempts. Please try again later." },
                { status: 429, headers: { ...rateLimitHeaders(rateLimit), "Cache-Control": "no-store" } }
            );
        }

        if (!hasDatabaseUrl) {
            return NextResponse.json(
                { error: "Registration service is temporarily unavailable." },
                { status: 503, headers: { "Cache-Control": "no-store" } }
            );
        }

        const body = await req.json();
        const parsed = mobileRegisterSchema.safeParse(body);
        if (!parsed.success) {
            return NextResponse.json(
                { error: parsed.error.issues[0]?.message || "Invalid registration details" },
                { status: 400, headers: { "Cache-Control": "no-store" } }
            );
        }

        const { name, password } = parsed.data;
        const email = parsed.data.email.trim().toLowerCase();

        const existingUser = await prisma.user.findFirst({
            where: { email: { equals: email, mode: "insensitive" } },
            select: { id: true },
        });

        const passwordHash = await bcrypt.hash(password, 10);
        if (existingUser) {
            return NextResponse.json(
                { success: true, message: NEUTRAL_MESSAGE },
                { headers: { "Cache-Control": "no-store" } }
            );
        }

        const verificationToken = crypto.randomBytes(32).toString("hex");
        await prisma.user.create({
            data: {
                name,
                email,
                passwordHash,
                role: "CONTRIBUTOR",
                status: "ACTIVE",
                verificationToken,
            },
        });

        await sendVerificationEmail(email, name, verificationToken);

        return NextResponse.json(
            { success: true, message: NEUTRAL_MESSAGE },
            { headers: { "Cache-Control": "no-store" } }
        );
    } catch (error) {
        console.error("Mobile Register Error:", error);
        return NextResponse.json(
            { error: "Internal Server Error" },
            { status: 500, headers: { "Cache-Control": "no-store" } }
        );
    }
}
