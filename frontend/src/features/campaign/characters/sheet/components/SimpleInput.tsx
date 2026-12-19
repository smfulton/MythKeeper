import { useId } from "react";

import type { SheetColumn } from "../types/sheet";
import { inputClass } from "./inputClass";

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
export default function SimpleInput({ column, value, fallback, required, maxLength, onChange }: SimpleInputProps) {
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
