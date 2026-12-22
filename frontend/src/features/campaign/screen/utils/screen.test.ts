import { describe, expect, it } from "vitest";

import type { DiceRoll, LiveMessageResponse } from "../../live/types/live";
import { addRolls, MAX_ROLLS, rollsOf, rollTime, TURN_ZOOM, viewOfTurn, type ScreenRoll } from "./screen";

const d20 = (value: number): DiceRoll => ({
    expression: "1d20", total: value, breakdown: `[${value}]`,
    terms: [{ type: "dice", sign: 1, count: 1, sides: 20, value, dice: [{ value, kept: true }] }]
});
const message = (text: string | null, rolls: DiceRoll[], speakerName: string | null = null) =>
    ({ id: "m", text, speakerName, authorName: "Robin", rollDetail: { rolls } }) as LiveMessageResponse;

describe("rollsOf", () => {
    it("says who rolled and what for, the character before the player", () => {
        expect(rollsOf(message("Stealth", [d20(12)]))[0]).toMatchObject({ who: "Robin", label: "Stealth", highlight: null });
        expect(rollsOf(message(null, [d20(20)], "Nyx"))[0]).toMatchObject({ who: "Nyx", label: "", highlight: "crit" });
    });

    it("keeps a chat line's words, not its dice", () => {
        const rolls = rollsOf(message("I swing [[1d20]] for [[1d8]]", [d20(1), d20(5)]));
        expect(rolls.map(roll => roll.label)).toEqual(["I swing … for …", "I swing … for …"]);
        expect(rollTime(rolls[0])).toBeGreaterThan(rollTime(rolls[1]));
        expect(rollsOf(message("[[1d20]]", [d20(4)]))[0].label).toBe("");
    });
});

describe("addRolls", () => {
    it("shows each once, and only the newest few", () => {
        const roll = (key: string) => ({ key }) as ScreenRoll;
        const five = ["a", "b", "c", "d", "e"].map(roll);
        const shown = addRolls(five.slice(0, 3), five.slice(2));
        expect(shown.map(r => r.key)).toEqual(["c", "d", "e"]);
        expect(shown).toHaveLength(MAX_ROLLS);
    });
});

describe("viewOfTurn", () => {
    it("comes closer, but never farther than the GM looked", () => {
        expect(viewOfTurn(null, { x: 0.2, y: 0.3 })).toEqual({ x: 0.2, y: 0.3, zoom: TURN_ZOOM });
        expect(viewOfTurn({ x: 0, y: 0, zoom: 4 }, { x: 0.2, y: 0.3 })?.zoom).toBe(4);
    });
});
