import { useState, type FormEvent } from "react";
import { ExternalLink, Shield, X } from "lucide-react";

import type { PartyMember } from "../types/party";
import type { SheetPlayAction } from "../types/sheet";
import { addCondition, conditionText, hpHealth } from "../utils/party";
import { formatNumber } from "../utils/sheetMath";
import { ResourceControl } from "./PlayControls";

/** "15/40 +5": what the character has, its maximum and what losses come out of first. */
function HpText({ hp }: { hp: NonNullable<PartyMember["hp"]> }) {
    const health = hpHealth(hp);
    const buffer = hp.buffer?.value ?? 0;
    return (
        <span className="tabular-nums">
            <span className={health === "DOWN" ? "line-through" : health === "BLOODIED" ? "text-red-600 dark:text-red-400" : ""}>
                {hp.current === null ? "–" : formatNumber(hp.current)}{hp.max !== null && `/${formatNumber(hp.max)}`}
            </span>
            {buffer > 0 && <span title={hp.buffer?.label}> +{formatNumber(buffer)}</span>}
        </span>
    );
}

/** One line with the character's defense and hit points, under the names its template gives them. */
export function MemberNumbers({ member }: { member: PartyMember }) {
    const { defense, hp } = member;
    if (!hp && !defense) {
        return null;
    }
    return (
        <p className="flex flex-wrap items-center gap-x-2 text-xs text-zinc-600 dark:text-zinc-400">
            {defense && (
                <span className="flex items-center gap-0.5 tabular-nums" title={defense.label}>
                    <Shield size={12} aria-label={defense.label} />
                    {defense.value === null ? "–" : formatNumber(defense.value)}
                </span>
            )}
            {hp && <span title={hp.field.label}><span className="sr-only">{hp.field.label} </span><HpText hp={hp} /></span>}
        </p>
    );
}

interface Props {
    member: PartyMember;
    busy: boolean;
    /** Tells whether it worked. */
    onPlay: (action: SheetPlayAction) => Promise<boolean>;
    sheetLink: string;
}

const chipButton = "rounded border border-zinc-300 px-1.5 py-0.5 hover:bg-zinc-100 disabled:opacity-40 dark:border-zinc-700 dark:hover:bg-zinc-800";
const input = "rounded border border-zinc-300 bg-white px-1.5 py-0.5 text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100";

/** What counts at the table, changed on the character's sheet: hit points and conditions. */
export default function MemberControls({ member, busy, onPlay, sheetLink }: Props) {
    const { hp, conditions } = member;
    const [name, setName] = useState("");
    const [rounds, setRounds] = useState("");

    async function handleAdd(event: FormEvent) {
        event.preventDefault();
        if (!conditions) {
            return;
        }
        const count = Number(rounds);
        const action = addCondition(conditions, name, rounds.trim() !== "" && Number.isInteger(count) && count > 0 ? count : null);
        if (!action || await onPlay(action)) {
            setName("");
            setRounds("");
        }
    }

    const suggestions = conditions?.field.columns?.find(column => column.key === conditions.name)?.suggestions ?? [];
    const listId = `conditions-${member.characterId}`;

    return (
        <div className="space-y-2 text-xs text-zinc-700 dark:text-zinc-300">
            {hp && (hp.current === null && hp.max === null ? (
                <p className="text-zinc-500">{hp.field.label}: not filled in on the sheet yet</p>
            ) : (
                <ResourceControl field={hp.field} current={hp.current ?? 0} max={hp.max} busy={busy} onPlay={onPlay}>
                    <p>{hp.field.label} <HpText hp={hp} /></p>
                </ResourceControl>
            ))}

            {conditions && (
                <div className="flex flex-wrap items-center gap-1">
                    {conditions.rows.map((row, index) => (
                        <span key={index} className="flex min-w-0 items-center gap-0.5 rounded-full bg-amber-100 px-2 py-0.5 text-amber-900 dark:bg-amber-950 dark:text-amber-200">
                            <span className="truncate">{conditionText(conditions, row)}</span>
                            <button
                                type="button"
                                disabled={busy}
                                onClick={() => void onPlay({ field: conditions.field.key, action: "REMOVE_ROW", row })}
                                aria-label={`Remove ${conditionText(conditions, row)}`}
                                className="rounded-full p-0.5 hover:text-red-600"
                            >
                                <X size={12} />
                            </button>
                        </span>
                    ))}
                    <form onSubmit={event => void handleAdd(event)} className="flex gap-1">
                        <input
                            value={name}
                            onChange={event => setName(event.target.value)}
                            list={listId}
                            maxLength={100}
                            placeholder="Add condition"
                            aria-label="Add a condition"
                            className={`w-28 ${input}`}
                        />
                        {conditions.rounds !== null && (
                            <input
                                value={rounds}
                                onChange={event => setRounds(event.target.value)}
                                inputMode="numeric"
                                maxLength={3}
                                placeholder="rounds"
                                aria-label="Rounds it lasts (optional)"
                                title="Optional: counts down at the end of each of its turns"
                                className={`w-14 ${input}`}
                            />
                        )}
                        {/* Two fields: Enter needs a submit button. */}
                        <button type="submit" disabled={busy} className={chipButton}>Add</button>
                        <datalist id={listId}>
                            {suggestions.map(suggestion => <option key={suggestion} value={suggestion} />)}
                        </datalist>
                    </form>
                </div>
            )}

            {/* A tab of its own: the map stays, and rolls reach the same chat. */}
            <a
                href={sheetLink}
                target="_blank"
                rel="noreferrer"
                className="inline-flex items-center gap-1 text-indigo-600 hover:text-indigo-500 dark:text-indigo-400"
            >
                <ExternalLink size={12} /> Open sheet
            </a>
        </div>
    );
}
