import { describe, expect, it } from "vitest";

import type { SheetDefinition } from "../types/sheet";
import { canRollCell, canRollField, damageAfter, hasRolls, isDice } from "./rolls";

const definition: SheetDefinition = {
    sections: [{
        key: "s", label: "S", fields: [
            { key: "attack", type: "CALCULATED", label: "Attack", roll: { dice: "1d20 + @attack" } },
            { key: "luck", type: "NUMBER", label: "Luck" },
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
const [attack, luck, attacks] = definition.sections[0].fields;
const [name, hit, damage] = attacks.columns ?? [];

describe("isDice", () => {
    it.each(["1d8+3", "d6", "2d6 + 1d4 - 1", "4", "2D6kh1", "d%", " 1d4 "])("reads %s", text => {
        expect(isDice(text)).toBe(true);
    });

    it.each(["", "1d8 slashing", "1d8++3", "2d", "one", "1d8 3", "1d8+", undefined, null, 5])("refuses %s", text => {
        expect(isDice(text)).toBe(false);
    });
});

describe("what can be rolled", () => {
    it("is a field with a roll whose numbers have a result", () => {
        expect(canRollField(attack, { attack: 5 })).toBe(true);
        expect(canRollField(attack, { attack: 0 })).toBe(true);
        expect(canRollField(attack, { attack: null })).toBe(false);
        expect(canRollField(luck, {})).toBe(false);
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
