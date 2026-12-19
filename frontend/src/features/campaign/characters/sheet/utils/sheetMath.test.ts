import { describe, expect, it } from "vitest";

// The same cases as SheetTemplateTest on the server.
import shared from "../../../../../../../backend/src/test/resources/sheet/sheet-cases.json";
import type { SheetDefinition, SheetNumbers, SheetValues } from "../types/sheet";
import { changedValues, formatBonus, formatFor, formatNumber, rebaseDraft, sheetCalculator } from "./sheetMath";

const definition = shared.template as unknown as SheetDefinition;

describe("sheetCalculator", () => {
    const calculate = sheetCalculator(definition);

    it.each(shared.cases)("computes the same as the server: $name", ({ values, computed }) => {
        expect(calculate(values as unknown as SheetValues)).toMatchObject(computed as unknown as SheetNumbers);
    });

    it("refuses formulas that use each other", () => {
        expect(() => sheetCalculator({
            sections: [{
                key: "s", label: "S", fields: [
                    { key: "a", type: "CALCULATED", label: "A", formula: "@b" },
                    { key: "b", type: "CALCULATED", label: "B", formula: "@a" }
                ]
            }]
        })).toThrow("uses itself");
    });
});

describe("numbers", () => {
    it("shows a missing result, decimals and signs", () => {
        expect([null, 3, 10 / 3].map(formatNumber)).toEqual(["–", "3", "3.33"]);
        expect([null, 3, 0, -1].map(formatBonus)).toEqual(["–", "+3", "+0", "-1"]);
        expect([formatFor({ signed: true }, 2), formatFor({}, 2)]).toEqual(["+2", "2"]);
    });
});

describe("changedValues", () => {
    it("keeps only real changes", () => {
        const loaded = { a: 1, b: "x", hp: { current: 3 } };
        expect(changedValues(loaded, { a: 1, b: null, c: null, d: 2, hp: { current: 3 } })).toEqual({ b: null, d: 2 });
    });
});

describe("rebaseDraft", () => {
    const loaded = { hp: { current: 20, max: 40 }, concentration: "Bless" };
    const newer = { hp: { current: 12, max: 40 }, concentration: "Web" };

    it("keeps what was typed, and lets the other half of a resource follow", () => {
        expect(rebaseDraft({ hp: { current: 20, max: 45 }, concentration: "Fly", luck: null }, loaded, newer))
            .toEqual({ hp: { current: 12, max: 45 }, concentration: "Fly", luck: null });
        expect(rebaseDraft({ hp: { current: 25, max: 40 } }, loaded, newer)).toEqual({ hp: { current: 25, max: 40 } });
    });

    it("leaves lists as they were edited", () => {
        const gear = [{ name: "Rope" }];
        expect(rebaseDraft({ gear }, {}, { gear: [] })).toEqual({ gear });
    });
});
