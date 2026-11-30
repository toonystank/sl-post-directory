export const BLOG_CATEGORIES = ["NEWS", "ALERT", "TARIFF", "GUIDE"] as const;
export type BlogCategory = (typeof BLOG_CATEGORIES)[number];

export function normalizeBlogCategory(raw?: string | null): BlogCategory {
    const upper = String(raw || "").trim().toUpperCase();
    if (upper === "NEWS" || upper === "ALERT" || upper === "TARIFF" || upper === "GUIDE") {
        return upper;
    }
    return "GUIDE";
}

export const MOBILE_BREAKING_DEFAULT_HOURS = 48;

/**
 * Determines whether a post is currently an active breaking alert.
 * On mobile, alerts without an explicit `breakingUntil` expire automatically after
 * `mobileDefaultWindowHours` (default 48h) so the mobile home screen stays uncluttered.
 */
export function isBreakingAlertActive(
    post: {
        published: boolean;
        featured: boolean;
        category: string;
        date: Date | string;
        breakingUntil?: Date | string | null;
    },
    opts?: { now?: Date; mobile?: boolean; mobileDefaultWindowHours?: number }
): boolean {
    if (!post.published || !post.featured || normalizeBlogCategory(post.category) !== "ALERT") {
        return false;
    }

    const nowMs = (opts?.now ?? new Date()).getTime();
    if (post.breakingUntil) {
        const untilMs = new Date(post.breakingUntil).getTime();
        if (!Number.isNaN(untilMs)) {
            return nowMs < untilMs;
        }
    }

    if (opts?.mobile) {
        const postDateMs = new Date(post.date).getTime();
        if (Number.isNaN(postDateMs)) return false;
        const windowHours = opts.mobileDefaultWindowHours ?? MOBILE_BREAKING_DEFAULT_HOURS;
        const windowMs = windowHours * 60 * 60 * 1000;
        return nowMs - postDateMs <= windowMs && nowMs >= postDateMs - 60_000;
    }

    return true;
}
