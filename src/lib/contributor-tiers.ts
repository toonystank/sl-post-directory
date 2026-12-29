export interface ContributorBadge {
    id: string;
    label: string;
    description: string;
    icon: "stamp" | "shield" | "pin" | "camera" | "star" | "award";
    earned: boolean;
}

export interface ContributorTierSummary {
    tier: string;
    level: number;
    xp: number;
    nextTierXp: number;
    progressPct: number;
    approvalRate: number;
    badges: ContributorBadge[];
}

const TIERS = [
    { level: 1, name: "Newcomer", minXp: 0, nextXp: 50 },
    { level: 2, name: "Local Scout", minXp: 50, nextXp: 150 },
    { level: 3, name: "Postal Contributor", minXp: 150, nextXp: 400 },
    { level: 4, name: "District Cartographer", minXp: 400, nextXp: 900 },
    { level: 5, name: "Master Postmaster", minXp: 900, nextXp: 2000 },
] as const;

export function computeContributorProfile(input: {
    approvedEdits: number;
    rejectedEdits: number;
    pendingEdits: number;
    totalEdits: number;
    bookmarksCount: number;
    twoFactorEnabled: boolean;
    emailVerified: boolean;
    role: string;
    gpsContributions?: number;
}): ContributorTierSummary {
    const approved = Math.max(0, input.approvedEdits);
    const rejected = Math.max(0, input.rejectedEdits);
    const decided = approved + rejected;
    const approvalRate = decided > 0 ? Math.round((approved / decided) * 100) : 100;

    const xp =
        approved * 35 +
        Math.max(0, input.pendingEdits) * 5 +
        (input.gpsContributions ?? 0) * 25 +
        (input.twoFactorEnabled ? 25 : 0) +
        (input.emailVerified ? 15 : 0) +
        Math.min(10, Math.max(0, input.bookmarksCount)) * 3;

    let currentTier: (typeof TIERS)[number] = TIERS[0];
    for (const candidate of TIERS) {
        if (xp >= candidate.minXp) {
            currentTier = candidate;
        }
    }

    const span = Math.max(1, currentTier.nextXp - currentTier.minXp);
    const progressPct =
        currentTier.level === TIERS[TIERS.length - 1].level
            ? 100
            : Math.min(100, Math.max(0, Math.round(((xp - currentTier.minXp) / span) * 100)));

    const isStaff = ["MODERATOR", "ADMIN", "SUPER_ADMIN"].includes(input.role);

    const badges: ContributorBadge[] = [
        {
            id: "first_edit",
            label: "First Dispatch",
            description: "Submitted your first post office update or addition",
            icon: "stamp",
            earned: input.totalEdits >= 1,
        },
        {
            id: "verified_contributor",
            label: "Verified Contributor",
            description: "At least 3 approved directory updates",
            icon: "award",
            earned: approved >= 3 || isStaff,
        },
        {
            id: "postal_cartographer",
            label: "Postal Cartographer",
            description: "Helped verify post office coordinates or 10+ approved edits",
            icon: "pin",
            earned: (input.gpsContributions ?? 0) >= 1 || approved >= 10,
        },
        {
            id: "security_shield",
            label: "2FA Protected",
            description: "Secured account with Two-Factor Authentication",
            icon: "shield",
            earned: input.twoFactorEnabled,
        },
        {
            id: "collector",
            label: "Saved Network",
            description: "Saved 3 or more post offices or villages for quick access",
            icon: "star",
            earned: input.bookmarksCount >= 3,
        },
    ];

    return {
        tier: isStaff && currentTier.level < 4 ? "Editorial Staff" : currentTier.name,
        level: currentTier.level,
        xp,
        nextTierXp: currentTier.nextXp,
        progressPct,
        approvalRate,
        badges,
    };
}
