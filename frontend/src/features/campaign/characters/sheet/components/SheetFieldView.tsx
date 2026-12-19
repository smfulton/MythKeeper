import { Check, X } from "lucide-react";

import type {
    SheetColumn,
    SheetDefinition,
    SheetField,
    SheetNumbers,
    SheetPlayAction,
    SheetRow,
    SheetValue
} from "../types/sheet";
import { canRollCell, type RollTarget } from "../utils/rolls";
import { formatBonus, formatFor, formatNumber, rankIndex, ranksOf, resourceOf } from "../utils/sheetMath";
import { AddRow, ResourceControl, SetControl, Stepper } from "./PlayControls";
import RollButton from "./RollButton";
import TrackBoxes from "./TrackBoxes";

interface Props {
    definition: SheetDefinition;
    field: SheetField;
    value: SheetValue | undefined;
    numbers: SheetNumbers;
    /** Rolls a cell of the list into the live chat; null while that isn't possible. */
    onRollCell: ((target: RollTarget, toGm: boolean) => void) | null;
    /** Changes it during play, and tells whether that worked; null while that isn't possible. */
    onPlay: ((action: SheetPlayAction) => Promise<boolean>) | null;
    /** A roll or a change is on its way. */
    busy: boolean;
}

const big = "text-lg font-semibold text-zinc-900 dark:text-zinc-100";
const small = "text-sm text-zinc-500";

/** What a field holds, for reading and, where the template allows it, for changing during play. */
export default function SheetFieldView({ definition, field, value, numbers, onRollCell, onPlay, busy }: Props) {
    if (onPlay && field.play && (field.type === "NUMBER" || field.type === "TEXT" || field.type === "CHECKBOX")) {
        return <SetControl field={field} value={value ?? null} busy={busy} onPlay={onPlay} />;
    }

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
            const resource = resourceOf(value);
            const { current } = resource;
            const max = field.maxFormula === undefined ? resource.max : numbers[`${field.key}_max`];
            const text = (
                <p className={`whitespace-nowrap ${big}`}>
                    {formatNumber(current)}
                    <span className="font-normal text-zinc-500">{" / "}{formatNumber(max)}</span>
                </p>
            );
            // One that was never filled in, such as spell slots the character doesn't have, stays out of the way.
            return onPlay && (typeof current === "number" || typeof max === "number")
                ? <ResourceControl field={field} current={current ?? 0} max={max ?? null} busy={busy} onPlay={onPlay}>{text}</ResourceControl>
                : text;
        }
        case "TRACK": {
            const ticked = typeof value === "number" ? value : 0;
            if (onPlay) {
                return (
                    <TrackBoxes
                        field={field}
                        ticked={ticked}
                        disabled={busy}
                        onChange={count => void onPlay({ field: field.key, action: "CHANGE", amount: count - ticked })}
                    />
                );
            }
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
                    onPlay={onPlay}
                    busy={busy}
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

type ListProps = Pick<Props, "field" | "numbers" | "onRollCell" | "onPlay" | "busy"> & { rows: SheetRow[] };

function ListView({ field, rows, numbers, onRollCell, onPlay, busy }: ListProps) {
    const columns = field.columns ?? [];
    const nameColumn = columns.find(column => column.type === "TEXT");
    const addRow = onPlay && field.play ? <AddRow field={field} busy={busy} onPlay={onPlay} /> : null;

    if (rows.length === 0) {
        return (
            <>
                <p className={small}>Nothing yet.</p>
                {addRow}
            </>
        );
    }

    const nameOf = (row: SheetRow) => String((nameColumn && row[nameColumn.key]) || field.label);

    function cell(column: SheetColumn, row: SheetRow) {
        const value = row[column.key];
        if (column.type === "CHECKBOX") {
            return value === true ? <Check size={16} aria-label="Yes" /> : null;
        }
        const text = typeof value === "number" ? formatFor(column, value) : value;
        const max = column.maxColumn ? row[column.maxColumn] : column.max;
        // A row that doesn't count anything has no buttons for it.
        if (onPlay && column.play && (typeof value === "number" || typeof max === "number")) {
            const count = typeof value === "number" ? value : 0;
            return (
                <Stepper
                    label={`${column.label}, ${nameOf(row)}`}
                    canLose={count > (column.min ?? -Infinity)}
                    canGain={typeof max !== "number" || count < max}
                    busy={busy}
                    onStep={amount => void onPlay({ field: field.key, action: "CHANGE", column: column.key, row, amount })}
                >
                    <span className="min-w-6 text-center">{formatFor(column, count)}</span>
                </Stepper>
            );
        }
        if (onRollCell && typeof text === "string" && canRollCell(column, row, numbers)) {
            return (
                <RollButton
                    label={[nameColumn && row[nameColumn.key], column.label].filter(Boolean).join(", ")}
                    text={text}
                    disabled={busy}
                    onRoll={toGm => onRollCell({ field: field.key, column: column.key, row }, toGm)}
                />
            );
        }
        return text;
    }

    return (
        <>
            <div className="mt-1 overflow-x-auto">
                <table className="w-full text-left text-sm">
                    <thead>
                        <tr className="text-zinc-500">
                            {columns.map(column => (
                                <th key={column.key} scope="col" className="py-1 pr-3 font-medium">{column.label}</th>
                            ))}
                            {addRow && <th scope="col" aria-label="Remove" />}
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
                                {onPlay && field.play && (
                                    <td className="w-8 align-top">
                                        <button
                                            type="button"
                                            disabled={busy}
                                            aria-label={`Remove ${nameOf(row)}`}
                                            title="Remove"
                                            onClick={() => void onPlay({ field: field.key, action: "REMOVE_ROW", row })}
                                            className="flex h-8 w-8 items-center justify-center rounded text-zinc-500 hover:bg-red-500/10 hover:text-red-500 disabled:opacity-50"
                                        >
                                            <X size={16} />
                                        </button>
                                    </td>
                                )}
                            </tr>
                        ))}
                    </tbody>
                </table>
            </div>
            {addRow}
        </>
    );
}
