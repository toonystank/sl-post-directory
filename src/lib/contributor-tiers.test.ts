import test from "node:test";
import assert from "node:assert/strict";
import { computeContributorProfile } from "./contributor-tiers";

test("computeContributorProfile starts a new unverified user at Level 1 Newcomer", () => {
    const result = computeContributorProfile({
        approvedEdits: 0,
        rejectedEdits: 0,
        pendingEdits: 0,
        totalEdits: 0,
        bookmarksCount: 0,
        twoFactorEnabled: false,
        emailVerified: false,
        role: "CONTRIBUTOR",
    });

    assert.equal(result.level, 1);
    assert.equal(result.tier, "Newcomer");
    assert.equal(result.xp, 0);
    assert.equal(result.badges.every((b) => !b.earned), true);
});

test("computeContributorProfile awards XP, approval rate, and badges cleanly", () => {
    const result = computeContributorProfile({
        approvedEdits: 12,
        rejectedEdits: 3,
        pendingEdits: 1,
        totalEdits: 16,
        bookmarksCount: 5,
        twoFactorEnabled: true,
        emailVerified: true,
        role: "CONTRIBUTOR",
    });

    assert.equal(result.approvalRate, 80);
    assert.ok(result.level >= 4);
    const earnedIds = new Set(result.badges.filter((b) => b.earned).map((b) => b.id));
    assert.ok(earnedIds.has("first_edit"));
    assert.ok(earnedIds.has("verified_contributor"));
    assert.ok(earnedIds.has("postal_cartographer"));
    assert.ok(earnedIds.has("security_shield"));
    assert.ok(earnedIds.has("collector"));
});

test("computeContributorProfile assigns Editorial Staff tier for staff below Level 4", () => {
    const result = computeContributorProfile({
        approvedEdits: 1,
        rejectedEdits: 0,
        pendingEdits: 0,
        totalEdits: 1,
        bookmarksCount: 0,
        twoFactorEnabled: true,
        emailVerified: true,
        role: "MODERATOR",
    });

    assert.equal(result.tier, "Editorial Staff");
});
