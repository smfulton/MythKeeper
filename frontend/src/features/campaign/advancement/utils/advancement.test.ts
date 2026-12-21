import { describe, expect, it } from "vitest";

import type { AdvancingCharacter, Award } from "../types/advancement";
import { awardPreview, awardText, eachGets, names, xpText } from "./advancement";

const character = (xp: number, level: number, nextLevelAt: number | null): AdvancingCharacter =>
    ({ id: "t", name: "Thorin", playedBy: null, mine: false, level, xp, nextLevelAt });

describe("advancement", () => {
    it("names one, two or more", () => {
        expect(names(["Thorin"])).toBe("Thorin");
        expect(names(["Thorin", "Lyra"])).toBe("Thorin and Lyra");
        expect(names(["Thorin", "Lyra", "Mira"])).toBe("Thorin, Lyra and Mira");
    });

    it("splits like the server and drops the rest", () => {
        expect(eachGets(1001, 2, true)).toBe(500);
        expect(eachGets(1001, 2, false)).toBe(1001);
        expect(eachGets(1, 2, true)).toBe(0);
        expect(eachGets(5, 0, false)).toBe(0);
    });

    it("previews an award", () => {
        expect(awardPreview("XP", 1001, true, ["Thorin", "Lyra"])).toBe("Thorin and Lyra get 500 XP each; 1 XP left over is dropped.");
        expect(awardPreview("LEVEL", 1, false, ["Thorin"])).toBe("Thorin gets 1 level.");
        expect(awardPreview("XP", 1, true, ["Thorin", "Lyra"])).toBeNull();
        expect(awardPreview("XP", 100, false, [])).toBeNull();
    });

    it("tells how far the next level is, where the rules say", () => {
        expect(xpText(character(1200, 2, null))).toBe("1,200 XP");
        expect(xpText(character(800, 2, 900))).toBe("800 XP · level 3 at 900");
        expect(xpText(character(900, 2, 900))).toBe("900 XP · ready for level 3");
    });

    it("words the history", () => {
        const award = (amounts: number[]): Award => ({
            id: "a", kind: "XP", reason: null, by: "gm", at: "",
            shares: amounts.map((amount, i) => ({ characterId: null, name: ["Lyra", "Thorin"][i], amount }))
        });
        expect(awardText(award([500, 500]))).toBe("+500 XP each: Lyra and Thorin");
        expect(awardText(award([500]))).toBe("+500 XP: Lyra");
        expect(awardText(award([300, 500]))).toBe("Lyra +300 XP, Thorin +500 XP");
    });
});
