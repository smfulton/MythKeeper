import type {
    ResourceValue,
    SheetDefinition,
    SheetField,
    SheetNumbers,
    SheetRank,
    SheetValue,
    SheetValues
} from "../types/sheet";
import { parseFormula, type Formula } from "./formula";

interface Calculation {
    formula: Formula;
    /** For a skill: what the character's rank adds. */
    skill?: { key: string; ranks: SheetRank[]; bonuses: (Formula | null)[] };
}

/** Works out a sheet's calculated values from what is filled in. */
export type SheetCalculator = (values: SheetValues) => SheetNumbers;

/**
 * Does in the page, while editing, what CompiledTemplate.java does on the server. Both run
 * sheet-cases.json. The server has checked the template, so a mistake in it throws here.
 */
export function sheetCalculator(definition: SheetDefinition): SheetCalculator {
    const fields = definition.sections.flatMap(section => section.fields);
    const unsorted = new Map<string, Calculation>();

    for (const field of fields) {
        switch (field.type) {
            case "ABILITY":
                unsorted.set(`${field.key}_mod`, { formula: parseFormula(field.modifier ?? "") });
                break;
            case "RESOURCE":
                if (field.maxFormula !== undefined) {
                    unsorted.set(`${field.key}_max`, { formula: parseFormula(field.maxFormula) });
                }
                break;
            case "CALCULATED":
                unsorted.set(field.key, { formula: parseFormula(field.formula ?? "") });
                break;
            case "SKILL": {
                const ranks = ranksOf(definition, field);
                unsorted.set(field.key, {
                    formula: parseFormula(field.base ?? ""),
                    skill: {
                        key: field.key,
                        ranks,
                        bonuses: ranks.map(rank => (rank.bonus === undefined ? null : parseFormula(rank.bonus)))
                    }
                });
                break;
            }
        }
    }

    const sorted = sort(unsorted);

    return values => {
        const numbers = inputs(fields, values);
        const results: SheetNumbers = {};
        const read = (name: string) => numbers.get(name);

        for (const [name, { formula, skill }] of sorted) {
            let result = formula.evaluate(read);
            if (result !== null && skill) {
                const bonus = skill.bonuses[rankIndex(skill.ranks, values[skill.key])];
                const extra = bonus ? bonus.evaluate(read) : 0;
                result = extra === null ? null : result + extra;
            }
            numbers.set(name, result);
            results[name] = result;
        }
        return results;
    };
}

/** The ranks of a SKILL field, lowest first. */
export function ranksOf(definition: SheetDefinition, field: SheetField): SheetRank[] {
    return definition.ranks?.[field.ranks ?? ""] ?? [];
}

/** An empty or unknown rank is the first one. */
export function rankIndex(ranks: SheetRank[], value: SheetValue | undefined): number {
    return Math.max(0, ranks.findIndex(rank => rank.key === value));
}

/** The numbers the character brings. An empty one counts as the field's default, or 0. */
function inputs(fields: SheetField[], values: SheetValues): Map<string, number | null> {
    const numbers = new Map<string, number | null>();
    for (const { key, type, default: fallback } of fields) {
        const value = values[key];
        if (type === "NUMBER" || type === "ABILITY" || type === "TRACK") {
            numbers.set(key, typeof value === "number" ? value : fallback ?? 0);
        } else if (type === "CHECKBOX") {
            numbers.set(key, value === true ? 1 : 0);
        } else if (type === "RESOURCE") {
            const resource = resourceOf(value);
            numbers.set(key, resource.current ?? 0);
            numbers.set(`${key}_max`, resource.max ?? 0);
        }
    }
    return numbers;
}

/** Whether a formula of a roll holds for the sheet as it is: it has a result other than 0. */
export function formulaHolds(
    formula: string,
    definition: SheetDefinition,
    values: SheetValues,
    computed: SheetNumbers
): boolean {
    const numbers = inputs(definition.sections.flatMap(section => section.fields), values);
    Object.entries(computed).forEach(([name, number]) => numbers.set(name, number));
    return Boolean(parseFormula(formula).evaluate(name => numbers.get(name)));
}

export function resourceOf(value: SheetValue | undefined): ResourceValue {
    return typeof value === "object" && value !== null && !Array.isArray(value) ? value : {};
}

/** Each calculation after the ones it uses. */
function sort(unsorted: Map<string, Calculation>): Map<string, Calculation> {
    const sorted = new Map<string, Calculation>();
    const path = new Set<string>();

    function add(name: string) {
        const calculation = unsorted.get(name);
        if (!calculation || sorted.has(name)) {
            return;
        }
        if (path.has(name)) {
            throw new Error(`The formula of ${name} uses itself`);
        }
        path.add(name);
        for (const formula of [calculation.formula, ...calculation.skill?.bonuses ?? []]) {
            formula?.names.forEach(add);
        }
        path.delete(name);
        sorted.set(name, calculation);
    }

    for (const name of unsorted.keys()) {
        add(name);
    }
    return sorted;
}

/** "–" for no result, at most two decimals. */
export function formatNumber(value: number | null | undefined): string {
    return value === null || value === undefined ? "–" : String(Math.round(value * 100) / 100);
}

/** A modifier or bonus: "+3", "+0", "-1". */
export function formatBonus(value: number | null | undefined): string {
    const text = formatNumber(value);
    return value === null || value === undefined || text.startsWith("-") ? text : `+${text}`;
}

/** A number as its field or column wants it: "signed" ones are bonuses. */
export function formatFor(field: { signed?: boolean }, value: number | null | undefined): string {
    return field.signed ? formatBonus(value) : formatNumber(value);
}

/**
 * The draft on top of a newer version of the sheet. A resource is one field with two numbers: the one
 * that wasn't edited follows the newer version.
 */
export function rebaseDraft(draft: SheetValues, loaded: SheetValues, newer: SheetValues): SheetValues {
    return Object.fromEntries(Object.entries(draft).map(([key, value]) => {
        if (typeof value !== "object" || value === null || Array.isArray(value)) {
            return [key, value];
        }
        const was = resourceOf(loaded[key]);
        const is = resourceOf(newer[key]);
        const part = (name: "current" | "max") =>
            (value[name] ?? null) === (was[name] ?? null) ? is[name] : value[name];
        return [key, { current: part("current"), max: part("max") }];
    }));
}

/** The fields of the draft that differ from what was loaded: what a save sends. */
export function changedValues(loaded: SheetValues, draft: SheetValues): SheetValues {
    return Object.fromEntries(Object.entries(draft)
        .filter(([key, value]) => JSON.stringify(value ?? null) !== JSON.stringify(loaded[key] ?? null)));
}
