import { useState, type MouseEvent } from "react";

import DieGlyph from "./DieGlyph";
import { ROLL_MODE_COMMANDS, TRAY_DICE, type RollMode } from "../../types/live";

interface Props {
    /** Sends a command such as "/roll 2d20kh1+3". */
    onRoll: (command: string) => void;
    mode: RollMode;
    onModeChange: (mode: RollMode) => void;
    /** Advantage and disadvantage buttons; not every game system has them. */
    showAdvantage: boolean;
}

type Edge = "none" | "adv" | "dis";

/** Builds the dice for a tray click: advantage and disadvantage only change a d20. */
function diceFor(sides: number, edge: Edge): string {
    if (sides === 20 && edge === "adv") {
        return "2d20kh1";
    }
    if (sides === 20 && edge === "dis") {
        return "2d20kl1";
    }
    return `1d${sides}`;
}

const MODE_LABELS: Record<RollMode, string> = { everyone: "Everyone", gm: "GM only", self: "Only me" };

/** One-click dice. Shift-click rolls to the GM whatever the mode. */
export default function DiceTray({ onRoll, mode, onModeChange, showAdvantage }: Props) {

    const [modifier, setModifier] = useState("");
    const [edge, setEdge] = useState<Edge>("none");

    function roll(sides: number, event: MouseEvent) {
        const value = Number.parseInt(modifier, 10);
        const bonus = Number.isFinite(value) && value !== 0 ? (value > 0 ? `+${value}` : `${value}`) : "";
        const command = event.shiftKey ? ROLL_MODE_COMMANDS.gm : ROLL_MODE_COMMANDS[mode];
        onRoll(`${command} ${diceFor(sides, edge)}${bonus}`);
        // Advantage is for one roll; the modifier stays for repeated rolls.
        setEdge("none");
    }

    const toggle = (value: Edge) => setEdge(current => (current === value ? "none" : value));
    const edgeButton = (value: Edge, label: string) => (
        <button
            type="button"
            onClick={() => toggle(value)}
            aria-pressed={edge === value}
            className={`rounded px-2 py-1 text-xs font-medium ${edge === value
                ? "bg-indigo-600 text-white"
                : "border border-zinc-300 text-zinc-600 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"}`}
        >
            {label}
        </button>
    );

    return (
        <div className="space-y-1.5" aria-label="Dice tray">
            <div className="flex flex-wrap items-center gap-1">
                {TRAY_DICE.map(sides => (
                    <button
                        key={sides}
                        type="button"
                        onClick={event => roll(sides, event)}
                        title={`Roll d${sides} (Shift: to the GM)`}
                        aria-label={`Roll d${sides}`}
                        className="flex flex-col items-center rounded-md px-1 py-0.5 hover:bg-zinc-100 dark:hover:bg-zinc-800"
                    >
                        <DieGlyph sides={sides} value={sides} size={26} />
                        <span className="text-[10px] text-zinc-500">d{sides}</span>
                    </button>
                ))}
            </div>
            <div className="flex flex-wrap items-center gap-2">
                <label className="flex items-center gap-1 text-xs text-zinc-500">
                    Mod
                    <input
                        type="number"
                        value={modifier}
                        onChange={e => setModifier(e.target.value)}
                        placeholder="0"
                        className="w-14 rounded border border-zinc-300 bg-white px-1.5 py-0.5 text-sm text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100"
                    />
                </label>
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
                        {(Object.keys(MODE_LABELS) as RollMode[]).map(value => (
                            <option key={value} value={value}>{MODE_LABELS[value]}</option>
                        ))}
                    </select>
                </label>
            </div>
        </div>
    );
}
