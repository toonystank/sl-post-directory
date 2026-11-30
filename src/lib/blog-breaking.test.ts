import { describe, it } from "node:test";
import assert from "node:assert/strict";
import { isBreakingAlertActive, MOBILE_BREAKING_DEFAULT_HOURS } from "./blog";

describe("isBreakingAlertActive", () => {
    const now = new Date("2026-11-30T12:00:00Z");

    it("returns true when ALERT is published, featured, and breakingUntil is in the future", () => {
        const active = isBreakingAlertActive(
            {
                published: true,
                featured: true,
                category: "ALERT",
                date: new Date("2026-11-30T08:00:00Z"),
                breakingUntil: new Date("2026-12-01T12:00:00Z"),
            },
            { now }
        );
        assert.equal(active, true);
    });

    it("returns false when breakingUntil is in the past", () => {
        const active = isBreakingAlertActive(
            {
                published: true,
                featured: true,
                category: "ALERT",
                date: new Date("2026-11-28T08:00:00Z"),
                breakingUntil: new Date("2026-11-30T11:59:00Z"),
            },
            { now }
        );
        assert.equal(active, false);
    });

    it("enforces default mobile window when breakingUntil is null", () => {
        const recent = {
            published: true,
            featured: true,
            category: "ALERT",
            date: new Date(now.getTime() - 6 * 60 * 60 * 1000),
            breakingUntil: null,
        };
        const stale = {
            published: true,
            featured: true,
            category: "ALERT",
            date: new Date(now.getTime() - (MOBILE_BREAKING_DEFAULT_HOURS + 2) * 60 * 60 * 1000),
            breakingUntil: null,
        };

        assert.equal(isBreakingAlertActive(recent, { now, mobile: false }), true);
        assert.equal(isBreakingAlertActive(recent, { now, mobile: true }), true);
        assert.equal(isBreakingAlertActive(stale, { now, mobile: false }), true);
        assert.equal(isBreakingAlertActive(stale, { now, mobile: true }), false);
    });

    it("returns false for non-ALERT categories or unfeatured or unpublished posts", () => {
        const future = new Date("2026-12-05T00:00:00Z");
        assert.equal(
            isBreakingAlertActive(
                { published: true, featured: true, category: "NEWS", date: now, breakingUntil: future },
                { now }
            ),
            false
        );
        assert.equal(
            isBreakingAlertActive(
                { published: true, featured: false, category: "ALERT", date: now, breakingUntil: future },
                { now }
            ),
            false
        );
        assert.equal(
            isBreakingAlertActive(
                { published: false, featured: true, category: "ALERT", date: now, breakingUntil: future },
                { now }
            ),
            false
        );
    });
});
