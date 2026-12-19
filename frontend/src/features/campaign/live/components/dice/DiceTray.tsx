import { useState, type MouseEvent } from "react";

import DieGlyph from "./DieGlyph";
import RollOptions from "./RollOptions";
import { TRAY_DICE, type RollMode } from "../../types/live";
import { trayCommand, type Edge } from "./trayCommand";

interface Props {
    /** Sends a command such as "/roll 2d20kh1+3". */
    onRoll: (command: string) => void;
    mode: RollMode;
    onModeChange: (mode: RollMode) => void;
    /** Advantage and disadvantage buttons; not every game system has them. */
    showAdvantage: boolean;
}

/** One-click dice. Shift-click rolls to the GM whatever the mode. */
export default function DiceTray({ onRoll, mode, onModeChange, showAdvantage }: Props) {

    const [modifier, setModifier] = useState("");
    const [edge, setEdge] = useState<Edge>("none");

    function roll(sides: number, event: MouseEvent) {
        onRoll(trayCommand(sides, edge, modifier, mode, event.shiftKey));
        // Advantage is for one roll; the modifier stays for repeated rolls.
        setEdge("none");
    }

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
                <RollOptions
                    edge={edge}
                    onEdgeChange={setEdge}
                    showAdvantage={showAdvantage}
                    mode={mode}
                    onModeChange={onModeChange}
                />
            </div>
        </div>
    );
}
