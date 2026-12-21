import { describe, expect, it } from "vitest";

import { backupFileName, parseBackup } from "./backup";

describe("campaign files", () => {
    it("names the file after the campaign", () => {
        expect(backupFileName("The Hollow King")).toBe("the-hollow-king.mythkeeper.json");
        expect(backupFileName("!!!")).toBe("campaign.mythkeeper.json");
    });

    it("takes only campaign files", () => {
        expect(parseBackup('{"format": "mythkeeper-campaign", "campaign": {"name": "A"}}')).toEqual({
            backup: { format: "mythkeeper-campaign", campaign: { name: "A" } }
        });
        expect(parseBackup("not json")).toHaveProperty("error");
        expect(parseBackup('{"format": "other"}')).toHaveProperty("error");
        expect(parseBackup("null")).toHaveProperty("error");
    });
});
