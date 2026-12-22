import { useState } from "react";
import { Scan, X } from "lucide-react";

import type { GridDiagonals, MapGrid } from "../../../maps/types/map";

interface Props {
    /** The grid being edited, already drawn on the map. */
    draft: MapGrid;
    onDraft: (draft: MapGrid) => void;
    /** True while the GM draws a box over the picture's own squares. */
    fitting: boolean;
    fitCount: number;
    onFitCount: (count: number) => void;
    onFit: () => void;
    hasGrid: boolean;
    busy: boolean;
    onSave: () => void;
    onRemove: () => void;
    onClose: () => void;
}

const input = "rounded border border-zinc-300 bg-white px-1.5 py-0.5 text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100";
const button = "rounded border border-zinc-300 px-2 py-0.5 disabled:opacity-40 dark:border-zinc-700";
const plain = "hover:bg-zinc-100 dark:hover:bg-zinc-800";

interface NumberFieldProps {
    label: string;
    value: number;
    step: number;
    min: number;
    max: number;
    onChange: (value: number) => void;
}

/** A number the map follows while typing; a half-typed or impossible value stays in the field only. */
function NumberField({ label, value, step, min, max, onChange }: NumberFieldProps) {
    const [text, setText] = useState<string | null>(null);
    return (
        <label className="flex items-center justify-between gap-2">
            {label}
            <input
                type="number"
                step={step}
                value={text ?? value}
                onChange={event => {
                    setText(event.target.value);
                    const next = Number(event.target.value);
                    if (event.target.value.trim() !== "" && next >= min && next <= max) {
                        onChange(next);
                    }
                }}
                onBlur={() => setText(null)}
                className={`${input} w-20`}
            />
        </label>
    );
}

/** GM: fits a square grid to the map on screen and sets its scale. Everyone sees it after Save. */
export default function GridPanel({ draft, onDraft, fitting, fitCount, onFitCount, onFit, hasGrid, busy, onSave, onRemove, onClose }: Props) {
    return (
        <section
            aria-label="Map grid"
            className="absolute left-2 top-2 z-30 w-60 space-y-2 rounded-lg border border-zinc-200 bg-white p-3 text-xs text-zinc-600 shadow-xl dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-300"
        >
            <div className="flex items-center justify-between">
                <h2 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100">Grid</h2>
                <button type="button" onClick={onClose} aria-label="Close without saving" className={`rounded p-0.5 ${plain}`}>
                    <X size={15} />
                </button>
            </div>

            <div className="space-y-1 rounded border border-zinc-200 p-2 dark:border-zinc-800">
                <div className="flex items-center gap-1">
                    <button
                        type="button"
                        onClick={onFit}
                        aria-pressed={fitting}
                        className={`${button} flex items-center gap-1 ${fitting ? "bg-indigo-600 text-white hover:bg-indigo-500" : plain}`}
                    >
                        <Scan size={13} /> Fit to picture
                    </button>
                    <select value={fitCount} onChange={e => onFitCount(Number(e.target.value))} aria-label="Squares to draw over" className={input}>
                        {[1, 2, 3, 4, 5, 10].map(count => <option key={count} value={count}>{count} × {count}</option>)}
                    </select>
                </div>
                <p>{fitting ? `Drag a box over exactly ${fitCount} × ${fitCount} squares of the map. Right-drag moves the map.` : "For maps with squares already drawn on them."}</p>
            </div>

            <NumberField label="Square size (px)" value={draft.cell} step={0.5} min={8} max={2048} onChange={cell => onDraft({ ...draft, cell })} />
            <NumberField label="Move right (px)" value={draft.offsetX} step={1} min={-8192} max={8192} onChange={offsetX => onDraft({ ...draft, offsetX })} />
            <NumberField label="Move down (px)" value={draft.offsetY} step={1} min={-8192} max={8192} onChange={offsetY => onDraft({ ...draft, offsetY })} />

            <div className="flex items-center gap-1">
                <NumberField label="One square is" value={draft.distance} step={1} min={0.1} max={100_000} onChange={distance => onDraft({ ...draft, distance })} />
                <input value={draft.unit} maxLength={10} onChange={e => onDraft({ ...draft, unit: e.target.value })} aria-label="Unit" className={`${input} w-12`} />
            </div>
            <label className="flex items-center justify-between gap-2">
                Diagonals
                <select value={draft.diagonals} onChange={e => onDraft({ ...draft, diagonals: e.target.value as GridDiagonals })} className={input}>
                    <option value="EQUAL">count as 1</option>
                    <option value="ALTERNATE">count 1, 2, 1…</option>
                    <option value="EXACT">real distance</option>
                </select>
            </label>
            <label className="flex items-center gap-2">
                <input type="checkbox" checked={draft.visible} onChange={e => onDraft({ ...draft, visible: e.target.checked })} />
                Draw the lines
            </label>
            <label className="flex items-center gap-2">
                <input type="checkbox" checked={draft.snap} onChange={e => onDraft({ ...draft, snap: e.target.checked })} />
                Snap tokens (Alt places freely)
            </label>

            <div className="flex gap-1">
                <button type="button" onClick={onSave} disabled={busy || !draft.unit.trim()} className="rounded bg-indigo-600 px-3 py-0.5 text-white hover:bg-indigo-500 disabled:opacity-50">
                    Save
                </button>
                <button type="button" onClick={onClose} className={`${button} ${plain}`}>Cancel</button>
                {hasGrid && (
                    <button type="button" onClick={onRemove} disabled={busy} className={`${button} ${plain} ml-auto text-red-600`}>Remove grid</button>
                )}
            </div>
        </section>
    );
}
