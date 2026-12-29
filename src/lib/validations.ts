import { z } from "zod";
import { isSafeExternalHttpUrl, isUploadcareImageUrl, normalizeUploadcareImageUrl } from "./security";

// Shared Schemas
export const emailSchema = z.string().trim().email("Invalid email address").max(100);
export const passwordSchema = z.string().min(8, "Password must be at least 8 characters").max(100);
export const nameSchema = z.string().trim().min(2, "Name must be at least 2 characters").max(60);

export const turnstileTokenSchema = z.string().nullable().optional();

export const USER_ROLES = ["CONTRIBUTOR", "MODERATOR", "ADMIN", "SUPER_ADMIN"] as const;
export const roleSchema = z.enum(USER_ROLES);
export const USER_STATUSES = ["ACTIVE", "SUSPENDED"] as const;
export const userStatusSchema = z.enum(USER_STATUSES);

// Mobile & Recovery Auth Payloads
export const mobileLoginSchema = z.object({
    email: emailSchema,
    password: z.string().min(1, "Password is required").max(100),
    token: z.string().trim().max(32).optional(),
    deviceName: z.string().trim().max(80).optional(),
    platform: z.enum(["ANDROID", "WEB"]).optional().default("ANDROID"),
});

export const mobileRegisterSchema = z.object({
    name: nameSchema,
    email: emailSchema,
    password: passwordSchema,
});

export const forgotPasswordSchema = z.object({
    email: emailSchema,
    turnstileToken: turnstileTokenSchema,
});

export const resetPasswordSchema = z.object({
    token: z.string().trim().min(20, "Invalid reset token").max(200),
    newPassword: passwordSchema,
});

export const resendVerificationSchema = z.object({
    email: emailSchema,
});

// User Profile & Bookmark Payloads
const optionalAvatarUrlSchema = z
    .string()
    .trim()
    .max(2048)
    .nullable()
    .optional()
    .refine((val) => !val || isUploadcareImageUrl(val), "Avatar must be uploaded via Uploadcare")
    .transform((val) => {
        if (val === undefined) return undefined;
        return val ? normalizeUploadcareImageUrl(val) : null;
    });

export const profileUpdateSchema = z.object({
    name: nameSchema.optional(),
    bio: z.string().trim().max(280, "Bio must be 280 characters or fewer").nullable().optional(),
    district: z.string().trim().max(60).nullable().optional(),
    phone: z
        .string()
        .trim()
        .max(24)
        .regex(/^[0-9+\-\s()]*$/, "Phone number contains invalid characters")
        .nullable()
        .optional(),
    avatarUrl: optionalAvatarUrlSchema,
    postOfficeId: z.string().trim().max(64).nullable().optional(),
    preferredLocale: z.enum(["en", "si", "ta"]).optional(),
    preferredCurrency: z.enum(["LKR", "USD"]).optional(),
});

export const bookmarkSchema = z.object({
    targetType: z.enum(["OFFICE", "PLACE"]),
    targetSlug: z.string().trim().min(1).max(160),
    label: z.string().trim().min(1).max(120),
    subtitle: z.string().trim().max(160).nullable().optional(),
    postalCode: z.string().trim().max(20).nullable().optional(),
});

// Admin Place / Village Editor Payload
export const adminPlaceUpdateSchema = z.object({
    name: z.string().trim().min(1).max(120).optional(),
    nameSi: z.string().trim().max(160).nullable().optional(),
    nameTa: z.string().trim().max(160).nullable().optional(),
    dsDivision: z.string().trim().min(1).max(100).optional(),
    district: z.string().trim().min(1).max(80).optional(),
    province: z.string().trim().min(1).max(80).optional(),
    placeType: z
        .enum(["DS_DIVISION", "TOWN", "SUBURB", "GN_DIVISION", "VILLAGE", "HAMLET", "ESTATE"])
        .optional(),
    latitude: z.number().min(5.5).max(10.1).optional(),
    longitude: z.number().min(79.3).max(82.2).optional(),
    coordPrecision: z.enum(["EXACT_POINT", "GN_CENTROID", "DS_CENTROID"]).optional(),
    population: z.number().int().min(0).max(5_000_000).optional(),
    indexable: z.boolean().optional(),
    recomputeNearest: z.boolean().optional(),
});

// Registration payload
export const registerSchema = z.object({
    name: nameSchema,
    email: emailSchema,
    password: passwordSchema,
    turnstileToken: turnstileTokenSchema,
});

// Edit Suggestion Payload
export const suggestSchema = z.object({
    officeId: z.string().trim().min(1, "Office ID is required").max(64),
    type: z.enum(["EDIT", "REMOVAL"]).default("EDIT"),
    name: z.string().trim().min(2, "Office name is required").max(100).optional(),
    postalCode: z.string().trim().max(20).optional(),
    reason: z.string().trim().max(500).optional(),

    // Auth info (Optional if logged in)
    submitterName: nameSchema.optional(),
    submitterEmail: emailSchema.optional(),
    submitterPassword: passwordSchema.optional(),
    turnstileToken: turnstileTokenSchema,

    // Dynamic fields
    newFieldName: z.string().trim().max(50).optional(),
    newFieldValue: z.string().trim().max(255).optional(),
}).passthrough(); // Allow dynamic field_* keys through; API routes filter by prefix

// Add Post Office Request Payload
export const suggestAddSchema = z.object({
    type: z.literal("ADD"),
    name: z.string().trim().min(2, "Office name must be at least 2 characters").max(100),
    postalCode: z.string().trim().min(2, "Postal code is required").max(20),
    reason: z.string().trim().max(500).optional(),

    // Auth info (Optional if logged in)
    submitterName: nameSchema.optional(),
    submitterEmail: emailSchema.optional(),
    submitterPassword: passwordSchema.optional(),
    turnstileToken: turnstileTokenSchema,
}).passthrough(); // Allow dynamic field_* keys through; API routes filter by prefix

// Create Office Payload (Admin)
export const customOfficeFieldSchema = z.object({
    name: z.string().trim().min(1, "Field name is required").max(60),
    value: z.string().trim().min(1, "Field value is required").max(300),
});

export const createOfficeSchema = z.object({
    name: z.string().trim().min(2, "Office name must be at least 2 characters").max(100),
    postalCode: z.string().trim().min(2, "Postal code is required").max(20),
    operatingHours: z.string().trim().max(200).nullable().optional(),
    services: z.array(z.string().trim().min(1).max(80)).max(30).optional(),
    rmsc: z.string().trim().max(120).nullable().optional(),
    latitude: z.number().min(-90).max(90).nullable().optional(),
    longitude: z.number().min(-180).max(180).nullable().optional(),
    customFields: z.array(customOfficeFieldSchema).max(60).optional(),
}).passthrough(); // Allow dynamic field_* keys through; API routes filter by prefix

// Update Office Payload (Admin)
export const updateOfficeSchema = z.object({
    name: z.string().trim().min(2, "Office name must be at least 2 characters").max(100),
    postalCode: z.string().trim().min(1, "Postal code is required").max(20),
    operatingHours: z.string().trim().max(200).nullable().optional(),
    services: z.array(z.string().trim().min(1).max(80)).max(30).optional(),
    rmsc: z.string().trim().max(120).nullable().optional(),
    latitude: z.number().min(-90).max(90).nullable().optional(),
    longitude: z.number().min(-180).max(180).nullable().optional(),
    customFields: z.array(customOfficeFieldSchema).max(60).optional(),
    newFieldName: z.string().trim().max(50).optional(),
    newFieldValue: z.string().trim().max(255).optional(),
    controllingOfficeId: z.string().trim().max(64).nullable().optional(),
    controlledOfficesIds: z.array(z.string().trim().min(1).max(64)).max(500).optional(),
}).passthrough();

// Blog & News Studio Payloads
export const blogCategorySchema = z.enum(["NEWS", "ALERT", "TARIFF", "GUIDE"]).default("GUIDE");

const optionalCoverImageSchema = z
    .string()
    .trim()
    .max(2048)
    .nullable()
    .optional()
    .refine(
        (val) => !val || isUploadcareImageUrl(val),
        "Cover photo must be uploaded via Uploadcare"
    )
    .transform((val) => {
        if (val === undefined) return undefined;
        return val ? normalizeUploadcareImageUrl(val) : null;
    });

const optionalSourceUrlSchema = z
    .string()
    .trim()
    .max(2048)
    .nullable()
    .optional()
    .refine((val) => {
        if (!val) return true;
        return isSafeExternalHttpUrl(val);
    }, "Official source URL must be a valid public https:// URL")
    .transform((val) => {
        if (val === undefined) return undefined;
        return val && val.length > 0 ? val : null;
    });

export const blogPostInputSchema = z.object({
    title: z.string().trim().min(3, "Headline must be at least 3 characters").max(200),
    slug: z.string().trim().min(2, "URL slug is required").max(160),
    excerpt: z.string().trim().max(400).optional().default(""),
    contentHtml: z.string().min(1, "Article content is required"),
    titleSi: z.string().trim().max(200).nullable().optional(),
    excerptSi: z.string().trim().max(400).nullable().optional(),
    contentHtmlSi: z.string().nullable().optional(),
    titleTa: z.string().trim().max(200).nullable().optional(),
    excerptTa: z.string().trim().max(400).nullable().optional(),
    contentHtmlTa: z.string().nullable().optional(),
    tags: z.array(z.string().trim().min(1).max(40)).max(12).optional().default([]),
    published: z.boolean().optional().default(true),
    category: blogCategorySchema,
    coverImage: optionalCoverImageSchema,
    coverCaption: z.string().trim().max(240).nullable().optional(),
    featured: z.boolean().optional().default(false),
    sourceUrl: optionalSourceUrlSchema,
    author: z.string().trim().min(1).max(80).optional(),
});

// Admin Bulk Operations Payload
export const adminBulkSchema = z.object({
    officeIds: z.array(z.string().trim().min(1).max(64)).min(1, "No offices selected").max(200),
    action: z.enum(["delete", "add_service", "remove_service"]),
    serviceQuery: z.string().trim().min(1).max(80).optional(),
});

// Admin User Management Payloads
export const adminCreateUserSchema = z.object({
    name: nameSchema,
    email: emailSchema,
    password: passwordSchema,
    role: roleSchema,
});

export const adminUpdateRoleSchema = z
    .object({
        role: roleSchema.optional(),
        status: userStatusSchema.optional(),
        mailRoutingBetaEnabled: z.boolean().optional(),
        revokeSessions: z.boolean().optional(),
    })
    .refine(
        (data) =>
            data.role !== undefined ||
            data.status !== undefined ||
            data.mailRoutingBetaEnabled !== undefined ||
            data.revokeSessions === true,
        "At least one update field (role, status, mailRoutingBetaEnabled, or revokeSessions) is required"
    );

export const userBetaFeaturesSchema = z.object({
    mailRoutingBetaEnabled: z.boolean(),
});

// Public Review Payload
export const reviewSchema = z.object({
    rating: z.number().int().min(1).max(5),
    content: z.string().trim().min(10, "Review must be at least 10 characters").max(1000),
    authorName: z.string().trim().min(2, "Name must be at least 2 characters").max(50),
    postOfficeId: z.string().trim().min(1).max(64),
    turnstileToken: turnstileTokenSchema,
});

// Community Photo Upload Payload
export const photoUploadSchema = z.object({
    url: z
        .string()
        .trim()
        .min(1, "URL is required")
        .max(2048)
        .refine(isUploadcareImageUrl, "Photo must be uploaded through the official Lanka Post uploader")
        .transform(normalizeUploadcareImageUrl),
    caption: z.string().trim().max(200).optional().default(""),
    turnstileToken: turnstileTokenSchema,
    uploadTicket: z.string().trim().min(10).max(512).optional(),
});

// 6-digit TOTP token validation
export const totpTokenSchema = z
    .string()
    .trim()
    .regex(/^\d{6}$/, "Verification code must be 6 digits");

// Password & 2FA management payloads
export const changePasswordSchema = z.object({
    currentPassword: z.string().min(1, "Current password is required").max(100),
    newPassword: passwordSchema,
});

export const disable2faSchema = z.object({
    password: z.string().min(1, "Password required to disable 2FA").max(100),
});

// Admin moderation & variable schemas
export const moderateRequestSchema = z.object({
    requestId: z.string().trim().min(1, "Request ID is required").max(64),
    action: z.enum(["APPROVE", "REJECT", "MORE_INFO"]),
    moderatorNote: z.string().trim().max(500).optional(),
});

export const reviewModerationSchema = z.object({
    reviewId: z.string().trim().min(1, "Review ID is required").max(64),
    action: z.enum(["APPROVE", "REJECT"]),
});

export const photoApprovalSchema = z.object({
    id: z.string().trim().min(1, "Photo ID is required").max(64),
});

const FORBIDDEN_VARIABLE_KEYS = new Set(["__proto__", "constructor", "prototype"]);

export const siteVariableSchema = z.object({
    key: z
        .string()
        .trim()
        .min(1, "Key is required")
        .max(80, "Key is too long")
        .regex(/^[a-zA-Z0-9_.-]+$/, "Key may only contain letters, numbers, '.', '-', or '_'")
        .refine((k) => !FORBIDDEN_VARIABLE_KEYS.has(k), "Invalid variable key"),
    value: z.string().trim().min(1, "Value is required").max(20_000, "Value is too large"),
    description: z.string().trim().max(300).optional(),
});

/**
 * Safely extracts and validates bounded `field_*` custom fields from dynamic form payloads.
 */
export function extractValidatedDynamicFields(
    data: Record<string, unknown>,
    maxFields = 50
): Array<{ name: string; value: string }> {
    const extracted: Array<{ name: string; value: string }> = [];
    for (const [key, rawValue] of Object.entries(data)) {
        if (!key.startsWith("field_") || typeof rawValue !== "string") continue;
        const name = key.slice("field_".length).trim();
        const value = rawValue.trim();
        if (!name || !value) continue;
        if (name.length > 60 || value.length > 300) {
            throw new Error("Custom field name or value exceeds maximum allowed length");
        }
        extracted.push({ name, value });
        if (extracted.length > maxFields) {
            throw new Error(`Too many custom fields (maximum ${maxFields})`);
        }
    }
    return extracted;
}
