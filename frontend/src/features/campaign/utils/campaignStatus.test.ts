import { describe, expect, it } from "vitest";

import type { CampaignResponse, CampaignStatus } from "../types/campaign";
import { byStatus, statusLabel } from "./campaignStatus";

const campaign = (id: string, status: CampaignStatus) => ({ id, status }) as CampaignResponse;

describe("campaign status", () => {
    it("labels", () => {
        expect(statusLabel("COMPLETED")).toBe("Completed");
        expect(statusLabel("ARCHIVED")).toBe("Archived");
    });

    it("puts active ones first, then completed, then archived, keeping their order", () => {
        const { active, putAway } = byStatus([
            campaign("a", "ARCHIVED"), campaign("b", "ACTIVE"), campaign("c", "COMPLETED"), campaign("d", "ACTIVE"), campaign("e", "COMPLETED")
        ]);
        expect(active.map(c => c.id)).toEqual(["b", "d"]);
        expect(putAway.map(c => c.id)).toEqual(["c", "e", "a"]);
    });
});
