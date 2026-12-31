import { useState } from "react";
import { Group as GroupIcon, Heart, Shield, Swords, Trash2, X } from "lucide-react";

import { COMMON_CONDITIONS, TOKEN_COLORS, type BulkTokenRequest, type MapTokenResponse } from "../../../maps/tokens/token";

interface Props {
    /** The selected tokens, two or more. */
    tokens: MapTokenResponse[];
    /** Resolves to a note on what changed, or an error. */
    onApply: (request: BulkTokenRequest) => Promise<string>;
    /** Shown when two or more enemies are selected. */
    onGroup?: () => void;
    /** Takes them all off the map. */
    onRemove: () => void;
    onClear: () => void;
}

const input = "rounded border border-zinc-300 bg-white px-1.5 py-0.5 text-xs text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100";
const button = "flex items-center gap-1 rounded border border-zinc-300 px-1.5 py-0.5 text-xs hover:bg-zinc-100 disabled:opacity-40 dark:border-zinc-700 dark:hover:bg-zinc-800";

/**
 * The GM's bar for a selection of tokens: damage or heal them all (half to those marked as saved),
 * add or take off a condition, group the enemies, delete them all. Ctrl+Z undoes a change.
 */
export default function SelectionBar({ tokens, onApply, onGroup, onRemove, onClear }: Props) {
    const [amount, setAmount] = useState("");
    const [saves, setSaves] = useState(false);
    const [saved, setSaved] = useState<Set<string>>(new Set());
    const [condition, setCondition] = useState("");
    const [note, setNote] = useState("");
    const [busy, setBusy] = useState(false);

    const value = Number(amount);
    const validAmount = amount.trim() !== "" && Number.isInteger(value) && value > 0;
    const ids = tokens.map(token => token.id);

    async function apply(request: Omit<BulkTokenRequest, "tokenIds">) {
        setBusy(true);
        setNote(await onApply({ tokenIds: ids, ...request }));
        setBusy(false);
    }

    function toggleSaved(id: string) {
        setSaved(current => {
            const next = new Set(current);
            if (next.has(id)) {
                next.delete(id);
            } else {
                next.add(id);
            }
            return next;
        });
    }

    return (
        <div
            role="toolbar"
            aria-label={`${tokens.length} tokens selected`}
            className="absolute left-14 right-3 top-3 z-20 mx-auto max-w-xl space-y-1.5 rounded-lg border border-zinc-200 bg-white/95 p-2 text-xs shadow-lg dark:border-zinc-800 dark:bg-zinc-950/95"

        >
            <div className="flex flex-wrap items-center gap-1.5">
                <span className="font-semibold text-zinc-900 dark:text-zinc-100">{tokens.length} selected</span>
                <form
                    onSubmit={event => { event.preventDefault(); if (validAmount) { void apply({ damage: value, halfIds: [...saved].filter(id => ids.includes(id)) }); } }}
                    className="flex items-center gap-1"
                >
                    <input
                        value={amount}
                        onChange={event => setAmount(event.target.value)}
                        inputMode="numeric"
                        placeholder="Amount"
                        aria-label="Damage or healing"
                        className={`${input} w-16`}
                    />
                    <button type="submit" disabled={!validAmount || busy} className={`${button} text-red-700 dark:text-red-400`} title="Take this off each one's HP (Enter)">
                        <Swords size={12} /> Damage
                    </button>
                    <button type="button" disabled={!validAmount || busy} onClick={() => void apply({ heal: value })} className={`${button} text-emerald-700 dark:text-emerald-400`}>
                        <Heart size={12} /> Heal
                    </button>
                    <button
                        type="button"
                        onClick={() => setSaves(open => !open)}
                        aria-expanded={saves}
                        className={`${button} ${saved.size > 0 ? "ring-1 ring-indigo-400" : ""}`}
                        title="Mark who saved: they take half"
                    >
                        <Shield size={12} /> Saved{saved.size > 0 ? `: ${saved.size}` : ""}
                    </button>
                </form>
                <form
                    onSubmit={event => { event.preventDefault(); if (condition.trim()) { void apply({ addConditions: [condition.trim()] }); } }}
                    className="flex items-center gap-1"
                >
                    <input
                        value={condition}
                        onChange={event => setCondition(event.target.value)}
                        list="selection-conditions"
                        maxLength={30}
                        placeholder="Condition"
                        aria-label="Condition"
                        className={`${input} w-24`}
                    />
                    <datalist id="selection-conditions">
                        {COMMON_CONDITIONS.map(name => <option key={name} value={name} />)}
                    </datalist>
                    <button type="submit" disabled={!condition.trim() || busy} className={button}>Add</button>
                    <button type="button" disabled={!condition.trim() || busy} onClick={() => void apply({ removeConditions: [condition.trim()] })} className={button}>
                        Remove
                    </button>
                </form>
                {onGroup && (
                    <button type="button" onClick={onGroup} className={button} title="Group the selected enemies (Ctrl+G)">
                        <GroupIcon size={12} /> Group
                    </button>
                )}
                <button
                    type="button"
                    onClick={onRemove}
                    disabled={busy}
                    className={`${button} text-red-700 dark:text-red-400`}
                    title="Delete the selected tokens from the map (Delete); Ctrl+Z puts them back"
                >
                    <Trash2 size={12} /> Delete
                </button>
                <button type="button" onClick={onClear} aria-label="Clear the selection (Esc)" title="Clear the selection (Esc)" className="ml-auto rounded p-0.5 text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-100">
                    <X size={14} />
                </button>
            </div>

            {saves && (
                <div className="flex flex-wrap items-center gap-1" aria-label="Who saved">
                    <span className="text-zinc-500">Saved, half damage:</span>
                    {tokens.map(token => {
                        const on = saved.has(token.id);
                        return (
                            <button
                                key={token.id}
                                type="button"
                                aria-pressed={on}
                                onClick={() => toggleSaved(token.id)}
                                title={token.name}
                                className={`rounded-full px-1.5 py-0.5 text-[11px] font-bold ${on ? "ring-2 ring-indigo-500" : "opacity-60"}`}
                                style={{ background: TOKEN_COLORS[token.kind].fill, color: TOKEN_COLORS[token.kind].text }}
                            >
                                {token.code}
                            </button>
                        );
                    })}
                    <button type="button" onClick={() => setSaved(new Set(ids))} className={button}>All</button>
                    <button type="button" onClick={() => setSaved(new Set())} className={button}>None</button>
                </div>
            )}

            {note && <p className="text-zinc-500" role="status">{note}</p>}
        </div>
    );
}
