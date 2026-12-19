import { describe, expect, it } from "vitest";

import type { PartyConditions, PartyHp, PartyMember } from "../types/party";
import { addCondition, conditionText, hpHealth, partyRests } from "./party";

const conditions: PartyConditions = {
    field: { key: "woes", type: "LIST", label: "Woes" },
    name: "what",
    rounds: "turns",
    rows: [{ what: "Cold", turns: 3, notes: "wet" }, { what: "Lost" }]
};

describe("conditionText", () => {
    it("shows the rounds when there are any", () => {
        expect(conditions.rows.map(row => conditionText(conditions, row))).toEqual(["Cold (3)", "Lost"]);
        expect(conditionText({ ...conditions, rounds: null }, conditions.rows[0])).toBe("Cold");
    });
});

describe("addCondition", () => {
    it("adds a row in the template's own columns", () => {
        expect(addCondition(conditions, " Dazed ", 2)).toEqual({ field: "woes", action: "ADD_ROW", row: { what: "Dazed", turns: 2 } });
        expect(addCondition(conditions, "Dazed", null)).toEqual({ field: "woes", action: "ADD_ROW", row: { what: "Dazed" } });
        expect(addCondition({ ...conditions, rounds: null }, "Dazed", 2)).toEqual({ field: "woes", action: "ADD_ROW", row: { what: "Dazed" } });
    });

    it("gives one that is there the new rounds, as a difference on the shown row", () => {
        expect(addCondition(conditions, "cold", 1)).toEqual({ field: "woes", action: "CHANGE", amount: -2, column: "turns", row: conditions.rows[0] });
        expect(addCondition(conditions, "Lost", 4)).toEqual({ field: "woes", action: "CHANGE", amount: 4, column: "turns", row: conditions.rows[1] });
    });

    it("sends nothing when nothing would change", () => {
        expect(addCondition(conditions, "  ", 1)).toBeNull();
        expect(addCondition(conditions, "Cold", 3)).toBeNull();
        expect(addCondition(conditions, "Lost", null)).toBeNull();
    });
});

describe("hpHealth", () => {
    it("is like the token's", () => {
        const hp = (current: number | null, max: number | null) => hpHealth({ current, max, buffer: null, field: conditions.field } as PartyHp);
        expect([hp(0, 10), hp(5, 10), hp(6, 10), hp(null, 10), hp(0, null)]).toEqual(["DOWN", "BLOODIED", null, null, null]);
    });
});

describe("partyRests", () => {
    it("puts the same rest of different templates together, each with its own key", () => {
        const member = (characterId: string, rests: PartyMember["rests"]) => ({ characterId, rests }) as PartyMember;
        const choices = partyRests([
            member("a", [{ key: "short", label: "Short rest" }, { key: "long", label: "Long rest" }]),
            member("b", []),
            member("c", [{ key: "night", label: "Long Rest" }])
        ]);
        expect(choices.map(({ label, resting }) => [label, ...resting.map(({ member: m, key }) => `${m.characterId} ${key}`)]))
            .toEqual([["Short rest", "a short"], ["Long rest", "a long", "c night"]]);
    });
});
