import { Plus, X } from "lucide-react";

import type { FieldType, SheetDefinition, SheetField, SheetNumbers, SheetRow, SheetValue } from "../types/sheet";
import { formatBonus, formatFor, formatNumber, rankIndex, ranksOf, resourceOf } from "../utils/sheetMath";
import { inputClass } from "./inputClass";
import SimpleInput from "./SimpleInput";
import TrackBoxes from "./TrackBoxes";

interface Props {
    definition: SheetDefinition;
    field: SheetField;
    value: SheetValue | undefined;
    numbers: SheetNumbers;
    onChange: (value: SheetValue) => void;
}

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
        case "TRACK":
            return <TrackBoxes field={field} ticked={typeof value === "number" ? value : 0} onChange={count => onChange(count || null)} />;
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
