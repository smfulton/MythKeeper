import { describe, expect, it } from "vitest";

import { d20Highlight } from "./highlight";
import { trayCommand } from "./trayCommand";
import type { DiceRoll } from "../../types/live";

describe("trayCommand", () => {
    it("rolls one die with the modifier", () => {
        expect(trayCommand(8, "none", "3", "everyone", false)).toBe("/roll 1d8+3");
        expect(trayCommand(6, "none", "-2", "everyone", false)).toBe("/roll 1d6-2");
        expect(trayCommand(6, "none", "", "everyone", false)).toBe("/roll 1d6");
        expect(trayCommand(6, "none", "0", "everyone", false)).toBe("/roll 1d6");
        expect(trayCommand(6, "none", "abc", "everyone", false)).toBe("/roll 1d6");
    });

    it("applies advantage and disadvantage to a d20 only", () => {
        expect(trayCommand(20, "adv", "5", "everyone", false)).toBe("/roll 2d20kh1+5");
        expect(trayCommand(20, "dis", "", "everyone", false)).toBe("/roll 2d20kl1");
        expect(trayCommand(8, "adv", "", "everyone", false)).toBe("/roll 1d8");
    });

    it("uses the roll mode, and Shift always rolls to the GM", () => {
        const toGm = trayCommand(20, "none", "", "gm", false);
        const self = trayCommand(20, "none", "", "self", false);
        expect(toGm).not.toBe(self);
        expect(toGm.startsWith("/roll")).toBe(false);
        expect(trayCommand(20, "none", "", "everyone", true)).toBe(toGm);
    });
});

describe("d20Highlight", () => {
    const roll = (sides: number, dice: { value: number; kept: boolean }[]) =>
        ({ terms: [{ type: "dice", sides, dice }] }) as unknown as DiceRoll;

    it("marks a kept natural 20 or 1", () => {
        expect(d20Highlight(roll(20, [{ value: 20, kept: true }]))).toBe("crit");
        expect(d20Highlight(roll(20, [{ value: 1, kept: true }]))).toBe("fumble");
    });

    it("ignores dropped dice and other dice", () => {
        expect(d20Highlight(roll(20, [{ value: 20, kept: false }, { value: 7, kept: true }]))).toBeNull();
        expect(d20Highlight(roll(6, [{ value: 1, kept: true }]))).toBeNull();
    });
});
