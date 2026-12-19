import { useId } from "react";
import { Plus, X } from "lucide-react";

import type { FieldType, SheetColumn, SheetDefinition, SheetField, SheetNumbers, SheetRow, SheetValue } from "../types/sheet";
import { formatBonus, formatFor, formatNumber, rankIndex, ranksOf, resourceOf } from "../utils/sheetMath";

interface Props {
    definition: SheetDefinition;
    field: SheetField;
    value: SheetValue | undefined;
    numbers: SheetNumbers;
    onChange: (value: SheetValue) => void;
}

const inputClass = `
    w-full min-w-0 rounded-lg border border-zinc-300 bg-white px-2 py-1.5 text-sm text-zinc-900
    dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100
`;
/** So that a list with many columns scrolls sideways instead of squeezing them. */
const cellWidth: Partial<Record<FieldType, string>> = { NUMBER: "min-w-20", TEXT: "min-w-32", LONG_TEXT: "min-w-60" };
/** The server's limits. */
const MAX_ROWS = 200;

/** One field while editing. The page shows its label, so the inputs repeat it for screen readers only. */
export default function SheetFieldInput({ definition, field, value, numbers, onChange }: Props) {
    switch (field.type) {
        case "ABILITY":
            return (
                <div className="flex items-center gap-2">
                    <SimpleInput column={{ ...field, type: "NUMBER" }} value={value} fallback={field.default} onChange={onChange} />
                    <span className="w-10 shrink-0 text-right font-semibold">{formatBonus(numbers[`${field.key}_mod`])}</span>
                </div>
            );
        case "SKILL": {
            const ranks = ranksOf(definition, field);
            return (
                <div className="flex items-center gap-2">
                    <select
                        aria-label={field.label}
                        value={ranks[rankIndex(ranks, value)]?.key}
                        // The first rank is what an empty skill has.
                        onChange={e => onChange(e.target.value === ranks[0].key ? null : e.target.value)}
                        className={inputClass}
                    >
                        {ranks.map(rank => <option key={rank.key} value={rank.key}>{rank.label}</option>)}
                    </select>
                    <span className="w-10 shrink-0 text-right font-semibold">{formatBonus(numbers[field.key])}</span>
                </div>
            );
        }
        case "CALCULATED":
            return <p className="py-1 text-lg font-semibold">{formatFor(field, numbers[field.key])}</p>;
        case "RESOURCE": {
            const resource = resourceOf(value);
            const part = (name: "current" | "max", label: string, min: number) => (
                <SimpleInput
                    column={{ key: name, type: "NUMBER", label: `${field.label}: ${label}`, min }}
                    value={resource[name]}
                    onChange={number => onChange({ ...resource, [name]: number })}
                />
            );
            return (
                <div className="flex items-center gap-2">
                    {part("current", "current", field.min ?? 0)}
                    <span className="text-zinc-500">/</span>
                    {field.maxFormula === undefined
                        ? part("max", "maximum", 0)
                        : <span className="w-10 shrink-0 font-semibold">{formatNumber(numbers[`${field.key}_max`])}</span>}
                </div>
            );
        }
        case "TRACK": {
            const ticked = typeof value === "number" ? value : 0;
            return (
                <div className="flex flex-wrap gap-1 py-1">
                    {Array.from({ length: field.boxes ?? 0 }, (_, index) => (
                        <button
                            key={index}
                            type="button"
                            aria-label={`${field.label}, box ${index + 1}`}
                            aria-pressed={index < ticked}
                            // Ticks up to here; the last ticked box unticks itself.
                            onClick={() => onChange(index + 1 === ticked ? index || null : index + 1)}
                            className={`h-6 w-6 rounded border ${index < ticked
                                ? "border-indigo-600 bg-indigo-600"
                                : "border-zinc-400 hover:border-indigo-500 dark:border-zinc-600"}`}
                        />
                    ))}
                </div>
            );
        }
        case "LIST":
            return <ListInput field={field} rows={Array.isArray(value) ? value : []} onChange={onChange} />;
        default:
            return (
                <SimpleInput
                    column={{ ...field, type: field.type }}
                    value={value}
                    fallback={field.default}
                    required={field.profile === "LEVEL"}
                    maxLength={field.profile === "RACE" || field.profile === "CLASS" ? 100 : undefined}
                    onChange={onChange}
                />
            );
    }
}

interface SimpleInputProps {
    column: SheetColumn;
    value: unknown;
    /** Shown while it is empty: what formulas count it as. */
    fallback?: number;
    required?: boolean;
    maxLength?: number;
    onChange: (value: string | number | boolean | null) => void;
}

/** A number, text or checkbox: a field of its own, or a cell of a list. */
function SimpleInput({ column, value, fallback, required, maxLength, onChange }: SimpleInputProps) {
    const listId = useId();
    switch (column.type) {
        case "NUMBER":
            return (
                <input
                    type="number"
                    aria-label={column.label}
                    min={column.min}
                    max={column.max}
                    step={column.decimals ? "any" : 1}
                    required={required}
                    placeholder={fallback?.toString()}
                    value={typeof value === "number" ? value : ""}
                    onChange={e => onChange(e.target.value === "" ? null : Number(e.target.value))}
                    className={inputClass}
                />
            );
        case "CHECKBOX":
            return (
                <input
                    type="checkbox"
                    aria-label={column.label}
                    checked={value === true}
                    onChange={e => onChange(e.target.checked || null)}
                    className="my-2 h-4 w-4 accent-indigo-600"
                />
            );
        case "LONG_TEXT":
            return (
                <textarea
                    aria-label={column.label}
                    rows={3}
                    value={typeof value === "string" ? value : ""}
                    onChange={e => onChange(e.target.value || null)}
                    className={inputClass}
                />
            );
        default:
            return (
                <>
                    <input
                        aria-label={column.label}
                        maxLength={maxLength ?? 200}
                        list={column.suggestions && listId}
                        value={typeof value === "string" ? value : ""}
                        onChange={e => onChange(e.target.value || null)}
                        className={inputClass}
                    />
                    {column.suggestions && (
                        <datalist id={listId}>
                            {column.suggestions.map(text => <option key={text} value={text} />)}
                        </datalist>
                    )}
                </>
            );
    }
}

function ListInput({ field, rows, onChange }: { field: SheetField; rows: SheetRow[]; onChange: (rows: SheetRow[]) => void }) {
    const columns = field.columns ?? [];

    return (
        <div className="mt-1 space-y-2">
            {rows.length > 0 && (
                <div className="overflow-x-auto">
                    <table className="w-full text-left text-sm">
                        <thead>
                            <tr className="text-zinc-500">
                                {columns.map(column => (
                                    <th key={column.key} scope="col" className="pb-1 pr-2 font-medium">{column.label}</th>
                                ))}
                                <th scope="col" aria-label="Remove" />
                            </tr>
                        </thead>
                        <tbody>
                            {rows.map((row, index) => (
                                <tr key={index}>
                                    {columns.map(column => (
                                        <td key={column.key} className={`pb-2 pr-2 align-top ${column.type === "NUMBER" ? "w-24" : ""}`}>
                                            <div className={cellWidth[column.type]}>
                                                <SimpleInput
                                                    column={{ ...column, label: `${column.label}, row ${index + 1}` }}
                                                    value={row[column.key]}
                                                    onChange={cell => onChange(rows.map((other, i) =>
                                                        (i === index ? { ...row, [column.key]: cell } : other)))}
                                                />
                                            </div>
                                        </td>
                                    ))}
                                    <td className="w-8 align-top">
                                        <button
                                            type="button"
                                            aria-label={`Remove row ${index + 1} of ${field.label}`}
                                            title="Remove"
                                            onClick={() => onChange(rows.filter((_, i) => i !== index))}
                                            className="rounded p-1.5 text-zinc-500 hover:bg-red-500/10 hover:text-red-500"
                                        >
                                            <X size={16} />
                                        </button>
                                    </td>
                                </tr>
                            ))}
                        </tbody>
                    </table>
                </div>
            )}
            {rows.length < MAX_ROWS && (
                <button
                    type="button"
                    onClick={() => onChange([...rows, {}])}
                    className="flex items-center gap-1 rounded-md border border-zinc-300 px-2 py-1 text-sm text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
                >
                    <Plus size={14} />
                    Add row
                </button>
            )}
        </div>
    );
}
