import type {
    SheetColumn,
    SheetDefinition,
    SheetField,
    SheetNumbers,
    SheetRoll,
    SheetRow,
    SheetValues
} from "../types/sheet";
import { formulaHolds } from "./sheetMath";

const TERM = "(?:\\d{0,3}d(?:\\d{1,4}|%)(?:k[hl]\\d{1,3})?|\\d{1,5})";
const DICE = new RegExp(`^\\s*[-+]?\\s*${TERM}(?:\\s*[-+]\\s*${TERM})*\\s*$`, "i");

/** A click on the sheet: which value, and for a list which row. The server works out the dice. */
export interface RollTarget {
    field: string;
    column?: string;
    row?: SheetRow;
    /** For a roll with a choice of dice. */
    die?: string;
}

/** Whether the text a player typed reads as dice ("1d8+3"). The server has the last word. */
export function isDice(text: unknown): boolean {
    return typeof text === "string" && DICE.test(text);
}

/** Whether a click on this field can roll: the template says so, now, and its numbers have a result. */
export function canRollField(
    definition: SheetDefinition,
    field: SheetField,
    values: SheetValues,
    numbers: SheetNumbers
): boolean {
    const { roll } = field;
    return roll !== undefined && hasNumbers(roll, numbers)
        && (roll.when === undefined || formulaHolds(roll.when, definition, values, numbers));
}

/** The different dice in a text: "3d8 and d10" gives d8 and d10. CompiledTemplate.java finds the same. */
export function diceIn(text: unknown): string[] {
    const sides = typeof text === "string"
        ? Array.from(text.matchAll(/(?<![a-z])d(\d{1,4})(?!\d)/gi), match => Number(match[1]))
        : [];
    return [...new Set(sides.filter(number => number >= 2 && number <= 1000))].map(number => `d${number}`);
}

/** The same for a cell of a list; an empty cell, or a text that isn't dice, has nothing to roll. */
export function canRollCell(column: SheetColumn, row: SheetRow, numbers: SheetNumbers): boolean {
    const { roll } = column;
    if (!roll) {
        return false;
    }
    return column.type === "TEXT"
        ? isDice(row[column.key])
        : hasNumbers(roll, numbers) && namesIn(roll, /@row\.([a-z][a-z0-9_]*)/g).every(name => typeof row[name] === "number");
}

/** The damage that follows an attack, when there is one to roll. */
export function damageAfter(definition: SheetDefinition, target: RollTarget, numbers: SheetNumbers): RollTarget | null {
    const columns = allFields(definition).find(field => field.key === target.field)?.columns;
    const attack = columns?.find(column => column.key === target.column);
    const damage = columns?.find(column => column.key === attack?.roll?.damage);
    return damage && target.row && canRollCell(damage, target.row, numbers)
        ? { ...target, column: damage.key }
        : null;
}

/** Whether anything on this sheet can be rolled. */
export function hasRolls(definition: SheetDefinition): boolean {
    return allFields(definition).some(field => field.roll || field.columns?.some(column => column.roll));
}

function allFields(definition: SheetDefinition): SheetField[] {
    return definition.sections.flatMap(section => section.fields);
}

/** Only the sheet's calculated names can be without a result. "@row.name" isn't one of them. */
function hasNumbers(roll: SheetRoll, numbers: SheetNumbers): boolean {
    return namesIn(roll, /@([a-z][a-z0-9_]*)\b(?!\.)/g).every(name => numbers[name] !== null);
}

function namesIn(roll: SheetRoll, pattern: RegExp): string[] {
    return Array.from(roll.dice.matchAll(pattern), match => match[1]);
}
