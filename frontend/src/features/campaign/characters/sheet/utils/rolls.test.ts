import { describe, expect, it } from "vitest";

import type { SheetDefinition } from "../types/sheet";
import { canRollCell, canRollField, damageAfter, diceIn, hasRolls, isDice } from "./rolls";

const definition: SheetDefinition = {
    sections: [{
        key: "s", label: "S", fields: [
            { key: "attack", type: "CALCULATED", label: "Attack", roll: { dice: "1d20 + @attack" } },
            { key: "luck", type: "NUMBER", label: "Luck" },
            { key: "hp", type: "RESOURCE", label: "HP", maxFormula: "@luck", roll: { dice: "1d8", when: "@hp < @hp_max" } },
            {
                key: "attacks", type: "LIST", label: "Attacks", columns: [
                    { key: "name", type: "TEXT", label: "Name" },
                    { key: "hit", type: "NUMBER", label: "To hit", roll: { dice: "1d20 + @row.hit", damage: "damage" } },
                    { key: "damage", type: "TEXT", label: "Damage", roll: { dice: "@row.damage" } }
                ]
            }
        ]
    }]
};
const [attack, luck, hp, attacks] = definition.sections[0].fields;
const [name, hit, damage] = attacks.columns ?? [];

describe("isDice", () => {
    it.each(["1d8+3", "d6", "2d6 + 1d4 - 1", "4", "2D6kh1", "d%", " 1d4 "])("reads %s", text => {
        expect(isDice(text)).toBe(true);
    });

    it.each(["", "1d8 slashing", "1d8++3", "2d", "one", "1d8 3", "1d8+", undefined, null, 5])("refuses %s", text => {
        expect(isDice(text)).toBe(false);
    });
});

describe("diceIn", () => {
    it.each([["d8", ["d8"]], ["3d8 and D10, d8", ["d8", "d10"]], ["word8, 5, d1, d20000", []], [undefined, []]])(
        "finds the dice in %s", (text, dice) => {
            expect(diceIn(text)).toEqual(dice);
        });
});

describe("what can be rolled", () => {
    it("is a field with a roll whose numbers have a result", () => {
        expect(canRollField(definition, attack, {}, { attack: 5 })).toBe(true);
        expect(canRollField(definition, attack, {}, { attack: 0 })).toBe(true);
        expect(canRollField(definition, attack, {}, { attack: null })).toBe(false);
        expect(canRollField(definition, luck, {}, {})).toBe(false);
    });

    it("is only what the template lets roll now", () => {
        expect(canRollField(definition, hp, { hp: { current: 3 } }, { hp_max: 5 })).toBe(true);
        expect(canRollField(definition, hp, {}, { hp_max: 5 })).toBe(true);
        expect(canRollField(definition, hp, { hp: { current: 5 } }, { hp_max: 5 })).toBe(false);
        expect(canRollField(definition, hp, { hp: { current: 3 } }, { hp_max: null })).toBe(false);
    });

    it("is a filled in cell of a column with a roll", () => {
        const sword = { name: "Sword", hit: 0, damage: "1d8+3" };
        expect(canRollCell(hit, sword, {})).toBe(true);
        expect(canRollCell(damage, sword, {})).toBe(true);
        expect(canRollCell(name, sword, {})).toBe(false);
        expect(canRollCell(hit, { name: "Fireball", damage: "8d6" }, {})).toBe(false);
        expect(canRollCell(damage, { damage: "a lot" }, {})).toBe(false);
    });

    it("is nothing on a sheet without rolls", () => {
        expect(hasRolls(definition)).toBe(true);
        expect(hasRolls({ sections: [{ key: "s", label: "S", fields: [luck] }] })).toBe(false);
    });
});

describe("damageAfter", () => {
    const sword = { name: "Sword", hit: 5, damage: "1d8+3" };

    it("follows an attack, from the same row", () => {
        expect(damageAfter(definition, { field: "attacks", column: "hit", row: sword }, {}))
            .toEqual({ field: "attacks", column: "damage", row: sword });
    });

    it("doesn't follow damage, a plain field, or an attack without dice", () => {
        expect(damageAfter(definition, { field: "attacks", column: "damage", row: sword }, {})).toBeNull();
        expect(damageAfter(definition, { field: "attack" }, {})).toBeNull();
        expect(damageAfter(definition, { field: "attacks", column: "hit", row: { hit: 5 } }, {})).toBeNull();
    });
});
