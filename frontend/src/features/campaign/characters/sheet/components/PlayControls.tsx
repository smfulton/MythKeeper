import { useState, type KeyboardEvent, type ReactNode } from "react";
import { Minus, Plus } from "lucide-react";

import type { SheetField, SheetPlayAction, SheetRow, SheetValue } from "../types/sheet";
import { inputClass } from "./inputClass";
import SimpleInput from "./SimpleInput";

/** Tells whether it worked. */
type Play = (action: SheetPlayAction) => Promise<boolean>;

const buttonClass = `
    rounded-md border border-zinc-300 bg-white px-2 py-1.5 text-sm text-zinc-700 hover:bg-zinc-100 disabled:opacity-40
    dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-300 dark:hover:bg-zinc-800
`;

/** Enter does this instead of submitting the page's form. */
function onEnter(action: () => void) {
    return (event: KeyboardEvent) => {
        if (event.key === "Enter") {
            event.preventDefault();
            action();
        }
    };
}

interface StepperProps {
    label: string;
    canLose: boolean;
    canGain: boolean;
    busy: boolean;
    onStep: (amount: 1 | -1) => void;
    /** The value, between the buttons. */
    children: ReactNode;
}

/** One down, one up. */
export function Stepper({ label, canLose, canGain, busy, onStep, children }: StepperProps) {
    const button = (amount: 1 | -1, allowed: boolean) => (
        <button
            type="button"
            disabled={busy || !allowed}
            aria-label={`${label}: one ${amount < 0 ? "less" : "more"}`}
            onClick={() => onStep(amount)}
            className={`flex h-8 w-8 shrink-0 items-center justify-center ${buttonClass}`}
        >
            {amount < 0 ? <Minus size={14} className="shrink-0" /> : <Plus size={14} className="shrink-0" />}
        </button>
    );
    return (
        <div className="flex items-center gap-1.5">
            {button(-1, canLose)}
            {children}
            {button(1, canGain)}
        </div>
    );
}

interface ResourceControlProps {
    field: SheetField;
    current: number;
    max: number | null;
    busy: boolean;
    onPlay: Play;
    children: ReactNode;
}

/** A resource with its buttons: one by one, or a typed amount when the template names the two directions. */
export function ResourceControl({ field, current, max, busy, onPlay, children }: ResourceControlProps) {
    const [amount, setAmount] = useState("");

    if (!field.amounts) {
        return (
            <Stepper
                label={field.label}
                canLose={current > (field.min ?? 0)}
                canGain={max === null || current < max}
                busy={busy}
                onStep={by => void onPlay({ field: field.key, action: "CHANGE", amount: by })}
            >
                {children}
            </Stepper>
        );
    }

    const typed = Number(amount);
    const valid = Number.isInteger(typed) && typed > 0;

    async function change(sign: 1 | -1) {
        if (await onPlay({ field: field.key, action: "CHANGE", amount: sign * typed })) {
            setAmount("");
        }
    }

    return (
        <div className="space-y-1">
            {children}
            <div className="flex flex-wrap items-center gap-1.5">
                <input
                    type="number"
                    inputMode="numeric"
                    min={1}
                    step={1}
                    placeholder="0"
                    aria-label={`${field.label}: amount`}
                    value={amount}
                    onChange={event => setAmount(event.target.value)}
                    // Which of the two it would be isn't clear.
                    onKeyDown={onEnter(() => undefined)}
                    className={`${inputClass} max-w-16`}
                />
                <button type="button" disabled={busy || !valid} onClick={() => void change(-1)} className={buttonClass}>
                    {field.amounts.lose}
                </button>
                <button type="button" disabled={busy || !valid} onClick={() => void change(1)} className={buttonClass}>
                    {field.amounts.gain}
                </button>
            </div>
        </div>
    );
}

/** A number, text or checkbox that is set to something else. */
export function SetControl({ field, value, busy, onPlay }: {
    field: SheetField;
    value: SheetValue;
    busy: boolean;
    onPlay: Play;
}) {
    /** What is typed, and what was there before: the server compares that. Null while nobody types. */
    const [draft, setDraft] = useState<{ value: SheetValue; shown: SheetValue } | null>(null);

    async function set(next: SheetValue, shown: SheetValue) {
        await onPlay({ field: field.key, action: "SET", value: next, shown });
        // Also when it didn't work: then it shows what someone else made of it.
        setDraft(null);
    }

    if (field.type === "CHECKBOX") {
        return (
            <input
                type="checkbox"
                aria-label={field.label}
                checked={value === true}
                disabled={busy}
                onChange={event => void set(event.target.checked || null, value)}
                className="my-2 h-5 w-5 accent-indigo-600"
            />
        );
    }

    const changed = draft !== null && draft.value !== draft.shown;
    const save = () => {
        if (draft && changed && !busy) {
            void set(draft.value, draft.shown);
        }
    };
    return (
        <div className="flex items-center gap-1.5" onKeyDown={onEnter(save)}>
            <SimpleInput
                column={{ ...field, type: field.type === "NUMBER" ? "NUMBER" : "TEXT" }}
                value={draft ? draft.value : value}
                fallback={field.default}
                onChange={next => setDraft(current => ({ value: next, shown: current ? current.shown : value }))}
            />
            {changed && (
                <button type="button" disabled={busy} onClick={save} className={buttonClass}>Set</button>
            )}
        </div>
    );
}

/** Adds a row to a list, such as a condition. */
export function AddRow({ field, busy, onPlay }: { field: SheetField; busy: boolean; onPlay: Play }) {
    const [row, setRow] = useState<SheetRow | null>(null);

    if (!row) {
        return (
            <button type="button" onClick={() => setRow({})} className={`mt-2 flex items-center gap-1 ${buttonClass}`}>
                <Plus size={14} />
                Add
            </button>
        );
    }

    const filled = Object.values(row).some(cell => cell !== null && cell !== "");

    async function add() {
        if (row && filled && !busy && await onPlay({ field: field.key, action: "ADD_ROW", row })) {
            setRow(null);
        }
    }

    return (
        <div
            role="group"
            aria-label={`Add to ${field.label}`}
            onKeyDown={onEnter(() => void add())}
            className="mt-2 grid gap-2 sm:grid-cols-2 md:grid-cols-3"
        >
            {field.columns?.map(column => (
                <label key={column.key} className="block text-xs text-zinc-500">
                    {column.label}
                    <SimpleInput
                        column={column}
                        value={row[column.key]}
                        onChange={cell => setRow(current => ({ ...current, [column.key]: cell }))}
                    />
                </label>
            ))}
            <div className="col-span-full flex gap-2">
                <button type="button" disabled={busy || !filled} onClick={() => void add()} className={buttonClass}>Add</button>
                <button type="button" onClick={() => setRow(null)} className={buttonClass}>Cancel</button>
            </div>
        </div>
    );
}
