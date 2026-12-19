import { describe, expect, it } from "vitest";

// The same cases as FormulaTest on the server.
import cases from "../../../../../../../backend/src/test/resources/sheet/formula-cases.json";
import { parseFormula } from "./formula";

const values = cases.values as Record<string, number | null>;

describe("parseFormula", () => {
    it.each(cases.results as [string, number | null][])("%s gives %s, as on the server", (text, expected) => {
        expect(parseFormula(text).evaluate(name => values[name])).toBe(expected);
    });

    it.each(cases.invalid)("refuses '%s'", text => {
        expect(() => parseFormula(text)).toThrow();
    });

    it("limits the length, the parts and the brackets", () => {
        expect(parseFormula("(".repeat(39) + "1" + ")".repeat(39)).evaluate(() => null)).toBe(1);
        for (const text of ["(".repeat(40) + "1" + ")".repeat(40), "-".repeat(41) + "1", "1" + "+1".repeat(100), " ".repeat(500) + "1"]) {
            expect(() => parseFormula(text)).toThrow();
        }
    });

    it("lists the names it uses", () => {
        expect([...parseFormula("@a + if(@b_2, @a, 1)").names]).toEqual(["a", "b_2"]);
    });
});
