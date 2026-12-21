import { describe, expect, it } from "vitest";

import type { RecentChange, RecentChangeKind } from "../types/recent";
import { canOpen, changeDetail, groupChanges, sinceFor } from "./recent";

const change = (kind: RecentChangeKind, title: string, detail: string | null = null, id: string | null = "x"): RecentChange =>
    ({ kind, id, title, detail, isNew: true, at: "2026-12-20T00:00:00Z" });

describe("since last session", () => {
    it("asks for the last session, or 7 or 30 days back", () => {
        const now = new Date("2026-12-20T12:00:00Z");
        expect(sinceFor("session", now)).toBeUndefined();
        expect(sinceFor("week", now)).toBe("2026-12-13T12:00:00.000Z");
        expect(sinceFor("month", now)).toBe("2026-11-20T12:00:00.000Z");
    });

    it("groups in a fixed order and keeps each group's order", () => {
        const groups = groupChanges([
            change("LOOT", "gold"), change("QUEST", "b"), change("AWARD", "xp"), change("QUEST", "a"), change("SESSION", "s")
        ]);
        expect(groups.map(g => g.label)).toEqual(["Session log", "Quests", "Loot and advancement"]);
        expect(groups[1].changes.map(c => c.title)).toEqual(["b", "a"]);
        expect(groups[2].changes.map(c => c.title)).toEqual(["gold", "xp"]);
    });

    it("words details", () => {
        expect(changeDetail(change("QUEST", "q", "COMPLETED"))).toBe("completed");
        expect(changeDetail(change("LOCATION", "l", "SETTLEMENT"))).toBe("Settlement");
        expect(changeDetail(change("JOURNAL", "j", "Ana"))).toBe("by Ana");
        expect(changeDetail(change("NPC", "n", null))).toBeNull();
    });

    it("opens what the search opens", () => {
        expect(canOpen(change("NPC", "n"))).toBe(true);
        expect(canOpen(change("HANDOUT", "h"))).toBe(false);
        expect(canOpen(change("LOOT", "l", null, null))).toBe(false);
    });
});
