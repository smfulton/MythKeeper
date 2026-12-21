import { useState, type ReactNode } from "react";
import { Eye, EyeOff, Lock, RotateCcw, Trash2, Unlock, X } from "lucide-react";

import { COMMON_CONDITIONS, type MapTokenResponse, type UpdateTokenRequest } from "../../../maps/tokens/token";
import CreatureSizeSelect from "../../../components/CreatureSizeSelect";
import { GARGANTUAN_SQUARES, sizeLabel, squaresOf } from "../../../types/creatureSize";
import type { Picture } from "../../../pictures/picture";
import PicturePicker from "../../../pictures/PicturePicker";
import { enemyGroup } from "../../utils/tabletop";
import { timedCondition, withCondition } from "../../utils/initiative";

interface Props {
    token: MapTokenResponse;
    /** The controls of the character's sheet, for who may change it. */
    sheet?: ReactNode;
    /** The sheet keeps them, so the token has none of its own to edit. */
    sheetKeeps?: { hp: boolean; conditions: boolean };
    isGm: boolean;
    /** The player's own character: they may set its conditions. */
    isOwn: boolean;
    picture: Picture | null;
    /** The other enemies of the same name; they can share its picture. */
    alike: MapTokenResponse[];
    onUpdate: (request: UpdateTokenRequest) => void;
    /** Saves a picture for the token, or takes it away with null; an enemy's also for the others given. */
    onPicture: (image: Blob | null, others: MapTokenResponse[]) => Promise<unknown>;
    onRemove: () => void;
}

const small = "rounded border border-zinc-300 px-1.5 py-0.5 text-xs hover:bg-zinc-100 dark:border-zinc-700 dark:hover:bg-zinc-800";
const sizeInput = "rounded border border-zinc-300 bg-white px-1 py-0.5 text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100";
const numberInput = "w-14 rounded border border-zinc-300 bg-white px-1 py-0.5 text-xs text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100";

/**
 * Inline controls for the selected token: HP, conditions, hide, lock, size, remove (GM); conditions (own token).
 * HP and conditions that a character's sheet keeps are changed there.
 */
export default function TokenEditor({ token, sheet, sheetKeeps, isGm, isOwn, picture, alike, onUpdate, onPicture, onRemove }: Props) {
    const [condition, setCondition] = useState("");
    const [rounds, setRounds] = useState("");
    // Edits start from the token; the parent remounts this editor (key) when the token changes.
    const [hp, setHp] = useState(token.hp?.toString() ?? "");
    const [maxHp, setMaxHp] = useState(token.maxHp?.toString() ?? "");

    const [forAll, setForAll] = useState(true);

    const canEditConditions = isGm || isOwn;
    const normal = token.normalSize;
    const resized = normal != null && (token.creatureSize !== normal || token.size !== squaresOf(normal));

    function addCondition(name: string) {
        const clean = name.trim();
        if (!clean) {
            return;
        }
        onUpdate({ conditions: withCondition(token.conditions, timedCondition(clean, rounds)) });
        setCondition("");
        setRounds("");
    }

    function saveHp() {
        const max = maxHp.trim() === "" ? null : Number(maxHp);
        const current = hp.trim() === "" ? null : Number(hp);
        if (max == null && current == null) {
            if (token.maxHp != null) {
                onUpdate({ clearHp: true });
            }
            return;
        }
        if (max == null || Number.isNaN(max) || (current != null && Number.isNaN(current))) {
            return;
        }
        if (max !== token.maxHp || (current ?? max) !== token.hp) {
            onUpdate({ maxHp: max, hp: current ?? max });
        }
    }

    function changeHp(delta: number) {
        if (token.hp == null || token.maxHp == null) {
            return;
        }
        const next = Math.min(token.maxHp, token.hp + delta);
        setHp(String(next));
        onUpdate({ hp: next });
    }

    return (
        <div
            className="mx-2 mb-2 space-y-2 rounded-md border border-zinc-200 bg-zinc-50 p-2 text-xs dark:border-zinc-800 dark:bg-zinc-900"
            onClick={event => event.stopPropagation()}
        >
            {sheet}
            {sheetKeeps?.hp ? null : isGm ? (
                <div className="flex flex-wrap items-center gap-1">
                    <span className="text-zinc-500">HP</span>
                    <input
                        value={hp}
                        onChange={e => setHp(e.target.value)}
                        onBlur={saveHp}
                        onKeyDown={e => e.key === "Enter" && saveHp()}
                        inputMode="numeric"
                        aria-label="Current HP"
                        className={numberInput}
                    />
                    <span className="text-zinc-500">/</span>
                    <input
                        value={maxHp}
                        onChange={e => setMaxHp(e.target.value)}
                        onBlur={saveHp}
                        onKeyDown={e => e.key === "Enter" && saveHp()}
                        inputMode="numeric"
                        aria-label="Max HP"
                        placeholder="max"
                        className={numberInput}
                    />
                    {token.maxHp != null && (
                        <span className="flex gap-0.5">
                            {[-5, -1, 1, 5].map(delta => (
                                <button key={delta} type="button" onClick={() => changeHp(delta)} className={small}>
                                    {delta > 0 ? `+${delta}` : delta}
                                </button>
                            ))}
                        </span>
                    )}
                </div>
            ) : isOwn && token.hp != null ? (
                <p className="text-zinc-600 dark:text-zinc-400">HP {token.hp} / {token.maxHp}</p>
            ) : null}

            {!sheetKeeps?.conditions && <div className="flex flex-wrap items-center gap-1">
                {token.conditions.length === 0 && !canEditConditions && <span className="text-zinc-500">No conditions</span>}
                {token.conditions.map(name => (
                    <span key={name} className="flex items-center gap-0.5 rounded-full bg-amber-100 px-2 py-0.5 text-amber-900 dark:bg-amber-950 dark:text-amber-200">
                        {name}
                        {canEditConditions && (
                            <button
                                type="button"
                                onClick={() => onUpdate({ conditions: token.conditions.filter(existing => existing !== name) })}
                                aria-label={`Remove ${name}`}
                                className="rounded-full hover:text-red-600"
                            >
                                <X size={11} />
                            </button>
                        )}
                    </span>
                ))}
                {canEditConditions && (
                    <form
                        onSubmit={e => { e.preventDefault(); addCondition(condition); }}
                        className="flex gap-1"
                    >
                        <input
                            value={condition}
                            onChange={e => setCondition(e.target.value)}
                            list="mk-conditions"
                            maxLength={24}
                            placeholder="Add condition"
                            aria-label="Add a condition"
                            className="w-28 rounded border border-zinc-300 bg-white px-1.5 py-0.5 text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100"
                        />
                        <input
                            value={rounds}
                            onChange={e => setRounds(e.target.value)}
                            inputMode="numeric"
                            maxLength={3}
                            placeholder="rounds"
                            aria-label="Rounds it lasts (optional)"
                            title="Optional: counts down at the end of each of its turns"
                            className="w-14 rounded border border-zinc-300 bg-white px-1.5 py-0.5 text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100"
                        />
                        {/* Two fields: Enter needs a submit button. */}
                        <button type="submit" className={small}>Add</button>
                        <datalist id="mk-conditions">
                            {COMMON_CONDITIONS.map(name => <option key={name} value={name} />)}
                        </datalist>
                    </form>
                )}
            </div>}

            {(isGm || isOwn) && (
                <div className="flex items-center gap-2 text-zinc-500">
                    <PicturePicker
                        picture={picture}
                        name={token.name}
                        editable
                        onChange={image => onPicture(image, forAll ? alike : [])}
                        className="size-9"
                    />
                    {token.kind !== "ENEMY" ? (
                        <span>Picture, on every map</span>
                    ) : alike.length > 0 ? (
                        <label className="flex items-center gap-1">
                            <input type="checkbox" checked={forAll} onChange={e => setForAll(e.target.checked)} />
                            Same picture for every {enemyGroup(token.name)} here ({alike.length + 1})
                        </label>
                    ) : (
                        <span>Picture</span>
                    )}
                </div>
            )}

            {isGm && token.kind === "ENEMY" && (
                <form
                    onSubmit={event => {
                        event.preventDefault();
                        const value = new FormData(event.currentTarget).get("playerName")?.toString().trim() ?? "";
                        if (value !== (token.playerName ?? "")) {
                            onUpdate({ playerName: value });
                        }
                    }}
                    className="flex items-center gap-1"
                >
                    <label className="flex min-w-0 flex-1 items-center gap-1 text-zinc-500" title="Players see this name in place of yours. Empty: yours">
                        Players see
                        <input
                            key={token.playerName ?? ""}
                            name="playerName"
                            defaultValue={token.playerName ?? ""}
                            maxLength={100}
                            placeholder={token.name}
                            className={`${sizeInput} min-w-0 flex-1`}
                        />
                    </label>
                    <button type="submit" className={small}>Save</button>
                </form>
            )}

            {isGm && (
                <div className="flex flex-wrap items-center gap-1">
                    <button type="button" onClick={() => onUpdate({ hidden: !token.hidden })} className={`${small} flex items-center gap-1`}>
                        {token.hidden ? <><Eye size={12} /> Reveal</> : <><EyeOff size={12} /> Hide</>}
                    </button>
                    <button type="button" onClick={() => onUpdate({ locked: !token.locked })} className={`${small} flex items-center gap-1`}>
                        {token.locked ? <><Unlock size={12} /> Unlock</> : <><Lock size={12} /> Lock</>}
                    </button>
                    <label className="flex items-center gap-1 text-zinc-500">
                        Size
                        <CreatureSizeSelect value={token.creatureSize} onChange={creatureSize => onUpdate({ creatureSize })} className={sizeInput} />
                    </label>
                    {token.creatureSize === "GARGANTUAN" && (
                        <select
                            value={token.size}
                            onChange={e => onUpdate({ creatureSize: "GARGANTUAN", size: Number(e.target.value) })}
                            aria-label="How wide it is"
                            className={sizeInput}
                        >
                            {GARGANTUAN_SQUARES.map(size => <option key={size} value={size}>{size * 5} ft</option>)}
                        </select>
                    )}
                    {resized && (
                        <button
                            type="button"
                            onClick={() => onUpdate({ creatureSize: normal })}
                            className={`${small} flex items-center gap-1`}
                            title={`Back to normal size (${sizeLabel(normal)})`}
                        >
                            <RotateCcw size={12} /> Normal size
                        </button>
                    )}
                    <button
                        type="button"
                        onClick={onRemove}
                        className={`${small} ml-auto flex items-center gap-1 text-red-600`}
                        title="Remove from the map (Delete; Ctrl+Z undoes)"
                    >
                        <Trash2 size={12} /> Remove
                    </button>
                </div>
            )}
        </div>
    );
}
