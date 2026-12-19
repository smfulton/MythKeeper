import { ROLL_MODE_LABELS, type RollMode } from "../../types/live";
import type { Edge } from "./trayCommand";

interface Props {
    edge: Edge;
    onEdgeChange: (edge: Edge) => void;
    /** Advantage and disadvantage buttons; not every game system has them. */
    showAdvantage: boolean;
    mode: RollMode;
    onModeChange: (mode: RollMode) => void;
}

/** Advantage or disadvantage for the next roll, and who sees it: for the dice tray and the sheet. */
export default function RollOptions({ edge, onEdgeChange, showAdvantage, mode, onModeChange }: Props) {
    const edgeButton = (value: Edge, label: string) => (
        <button
            type="button"
            onClick={() => onEdgeChange(edge === value ? "none" : value)}
            aria-pressed={edge === value}
            className={`rounded px-2 py-1 text-xs font-medium ${edge === value
                ? "bg-indigo-600 text-white"
                : "border border-zinc-300 text-zinc-600 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"}`}
        >
            {label}
        </button>
    );

    return (
        <>
            {showAdvantage && (
                <>
                    {edgeButton("adv", "Adv")}
                    {edgeButton("dis", "Dis")}
                </>
            )}
            <label className="ml-auto flex items-center gap-1 text-xs text-zinc-500">
                Roll to
                <select
                    value={mode}
                    onChange={e => onModeChange(e.target.value as RollMode)}
                    className="rounded border border-zinc-300 bg-white px-1 py-0.5 text-xs text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100"
                >
                    {(Object.keys(ROLL_MODE_LABELS) as RollMode[]).map(value => (
                        <option key={value} value={value}>{ROLL_MODE_LABELS[value]}</option>
                    ))}
                </select>
            </label>
        </>
    );
}
