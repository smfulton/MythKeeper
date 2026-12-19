import { Check } from "lucide-react";

import type { SheetColumn, SheetDefinition, SheetField, SheetNumbers, SheetRow, SheetValue } from "../types/sheet";
import { canRollCell, type RollTarget } from "../utils/rolls";
import { formatBonus, formatFor, formatNumber, rankIndex, ranksOf, resourceOf } from "../utils/sheetMath";
import RollButton from "./RollButton";

interface Props {
    definition: SheetDefinition;
    field: SheetField;
    value: SheetValue | undefined;
    numbers: SheetNumbers;
    /** Rolls a cell of the list into the live chat; null while that isn't possible. */
    onRollCell: ((target: RollTarget, toGm: boolean) => void) | null;
    rolling: boolean;
}

const big = "text-lg font-semibold text-zinc-900 dark:text-zinc-100";
const small = "text-sm text-zinc-500";

/** What a field holds, for reading. */
export default function SheetFieldView({ definition, field, value, numbers, onRollCell, rolling }: Props) {
    // What the formulas count an empty number as.
    const filledIn = typeof value === "number" ? value : field.default;

    switch (field.type) {
        case "ABILITY":
            return (
                <p className={big}>
                    {formatBonus(numbers[`${field.key}_mod`])}
                    <span className={`ml-2 font-normal ${small}`}>{formatNumber(filledIn)}</span>
                </p>
            );
        case "SKILL": {
            const ranks = ranksOf(definition, field);
            return (
                <p className={big}>
                    {formatBonus(numbers[field.key])}
                    <span className={`ml-2 font-normal ${small}`}>{ranks[rankIndex(ranks, value)]?.label}</span>
                </p>
            );
        }
        case "CALCULATED":
            return <p className={big}>{formatFor(field, numbers[field.key])}</p>;
        case "NUMBER":
            return <p className={big}>{formatFor(field, filledIn)}</p>;
        case "RESOURCE": {
            const { current, max } = resourceOf(value);
            return (
                <p className={big}>
                    {formatNumber(current)}
                    <span className="font-normal text-zinc-500">
                        {" / "}{formatNumber(field.maxFormula === undefined ? max : numbers[`${field.key}_max`])}
                    </span>
                </p>
            );
        }
        case "TRACK": {
            const ticked = typeof value === "number" ? value : 0;
            return (
                <p className="mt-1 flex flex-wrap gap-1" role="img" aria-label={`${ticked} of ${field.boxes}`}>
                    {Array.from({ length: field.boxes ?? 0 }, (_, index) => (
                        <span
                            key={index}
                            className={`h-5 w-5 rounded border ${index < ticked
                                ? "border-indigo-600 bg-indigo-600"
                                : "border-zinc-400 dark:border-zinc-600"}`}
                        />
                    ))}
                </p>
            );
        }
        case "CHECKBOX":
            return <p className={big}>{value === true ? "Yes" : "No"}</p>;
        case "LIST":
            return (
                <ListView
                    field={field}
                    rows={Array.isArray(value) ? value : []}
                    numbers={numbers}
                    onRollCell={onRollCell}
                    rolling={rolling}
                />
            );
        default:
            return (
                <p className="whitespace-pre-line break-words text-zinc-900 dark:text-zinc-100">
                    {typeof value === "string" ? value : "–"}
                </p>
            );
    }
}

type ListProps = Pick<Props, "field" | "numbers" | "onRollCell" | "rolling"> & { rows: SheetRow[] };

function ListView({ field, rows, numbers, onRollCell, rolling }: ListProps) {
    const columns = field.columns ?? [];
    const nameColumn = columns.find(column => column.type === "TEXT");

    if (rows.length === 0) {
        return <p className={small}>Nothing yet.</p>;
    }

    function cell(column: SheetColumn, row: SheetRow) {
        const value = row[column.key];
        if (column.type === "CHECKBOX") {
            return value === true ? <Check size={16} aria-label="Yes" /> : null;
        }
        const text = typeof value === "number" ? formatFor(column, value) : value;
        if (onRollCell && typeof text === "string" && canRollCell(column, row, numbers)) {
            return (
                <RollButton
                    label={[nameColumn && row[nameColumn.key], column.label].filter(Boolean).join(", ")}
                    text={text}
                    disabled={rolling}
                    onRoll={toGm => onRollCell({ field: field.key, column: column.key, row }, toGm)}
                />
            );
        }
        return text;
    }

    return (
        <div className="mt-1 overflow-x-auto">
            <table className="w-full text-left text-sm">
                <thead>
                    <tr className="text-zinc-500">
                        {columns.map(column => (
                            <th key={column.key} scope="col" className="py-1 pr-3 font-medium">{column.label}</th>
                        ))}
                    </tr>
                </thead>
                <tbody>
                    {rows.map((row, index) => (
                        <tr key={index} className="border-t border-zinc-200 text-zinc-900 dark:border-zinc-800 dark:text-zinc-100">
                            {columns.map(column => (
                                <td key={column.key} className="py-1.5 pr-3 align-top">
                                    <div className={`whitespace-pre-line ${column.type === "LONG_TEXT" ? "min-w-60" : column.type === "TEXT" ? "min-w-24" : ""}`}>{cell(column, row)}</div>
                                </td>
                            ))}
                        </tr>
                    ))}
                </tbody>
            </table>
        </div>
    );
}
