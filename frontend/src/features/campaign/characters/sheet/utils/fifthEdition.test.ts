import { describe, expect, it } from "vitest";

// The preset as the migration stores it, and the same cases as FifthEditionSheetTest on the server.
import migration from "../../../../../../../backend/src/main/resources/db/migration/V24__fifth_edition_rolls.sql?raw";
import shared from "../../../../../../../backend/src/test/resources/sheet/fifth-edition-cases.json";
import type { SheetDefinition, SheetNumbers, SheetValues } from "../types/sheet";
import { sheetCalculator } from "./sheetMath";

const definition = JSON.parse(migration.split("$json$")[1]) as SheetDefinition;

describe("the 5th Edition preset", () => {
    const calculate = sheetCalculator(definition);

    it.each(shared.cases)("computes the same as the server: $name", ({ values, computed }) => {
        expect(calculate(values as unknown as SheetValues)).toMatchObject(computed as unknown as SheetNumbers);
    });
});
