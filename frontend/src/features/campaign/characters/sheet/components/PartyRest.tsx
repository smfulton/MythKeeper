import { useEffect, useState } from "react";

import { getErrorMessage } from "../../../../../api/client";
import { previewRest, takeRest } from "../services/sheetApi";
import type { SheetRecovery } from "../types/sheet";
import type { PartyRestChoice } from "../utils/party";
import { formatNumber } from "../utils/sheetMath";

interface Props {
    /** Whenever it changes, what the rest gives back is asked again. */
    choice: PartyRestChoice;
    onClose: () => void;
}

/** A rest for several characters at once: what each gets back, by its own sheet, to leave some out. */
export default function PartyRest({ choice, onClose }: Props) {
    const { label, resting } = choice;
    /** By character; one that is missing is still being worked out. */
    const [changes, setChanges] = useState<Record<string, SheetRecovery[]>>({});
    const [errors, setErrors] = useState<Record<string, string>>({});
    const [left, setLeft] = useState<ReadonlySet<string>>(new Set());
    const [saving, setSaving] = useState(false);

    useEffect(() => {
        let cancelled = false;
        for (const { member, key } of resting) {
            previewRest(member.campaignId, member.characterId, key)
                .then(list => !cancelled && setChanges(current => ({ ...current, [member.characterId]: list })))
                .catch(err => !cancelled && setErrors(current => ({
                    ...current, [member.characterId]: getErrorMessage(err, "Could not work out the rest.")
                })));
        }
        return () => {
            cancelled = true;
        };
    }, [resting]);

    const chosen = resting.filter(({ member }) => !left.has(member.characterId) && changes[member.characterId]?.length > 0);

    async function handleRest() {
        setSaving(true);
        const failed: Record<string, string> = {};
        for (const { member, key } of chosen) {
            const { characterId, campaignId } = member;
            try {
                await takeRest(member, key, changes[characterId], []);
            } catch (err) {
                failed[characterId] = getErrorMessage(err, "Could not take the rest.");
                // Someone may have changed the sheet: show what it gives back now.
                previewRest(campaignId, characterId, key)
                    .then(list => setChanges(current => ({ ...current, [characterId]: list })))
                    .catch(() => undefined);
            }
        }
        setErrors(failed);
        setSaving(false);
        if (Object.keys(failed).length === 0) {
            onClose();
        }
    }

    function toggle(characterId: string) {
        setLeft(current => {
            const next = new Set(current);
            if (!next.delete(characterId)) {
                next.add(characterId);
            }
            return next;
        });
    }

    return (
        <section
            aria-label={`${label} for the party`}
            className="mx-2 mb-2 space-y-2 rounded-md border border-zinc-200 bg-zinc-50 p-2 text-xs dark:border-zinc-800 dark:bg-zinc-900"
        >
            <p className="font-semibold text-zinc-900 dark:text-zinc-100">{label}</p>
            <ul className="space-y-1.5">
                {resting.map(({ member: { characterId, characterName } }) => {
                    const list = changes[characterId];
                    return (
                        <li key={characterId}>
                            <label className="flex items-start gap-1.5 text-zinc-900 dark:text-zinc-100">
                                <input
                                    type="checkbox"
                                    checked={!left.has(characterId)}
                                    disabled={saving || !list?.length}
                                    onChange={() => toggle(characterId)}
                                    className="mt-0.5 accent-indigo-600"
                                />
                                <span className="min-w-0 break-words">
                                    {characterName}
                                    <span className="block text-zinc-500">
                                        {!list ? "Working it out..."
                                            : list.length === 0 ? "Nothing to recover"
                                                : list.map(({ label: what, from, to }) => `${what} ${formatNumber(from)} → ${formatNumber(to)}`).join(", ")}
                                    </span>
                                </span>
                            </label>
                            {errors[characterId] && <p role="alert" className="text-red-500">{errors[characterId]}</p>}
                        </li>
                    );
                })}
            </ul>
            <div className="flex gap-1.5">
                <button
                    type="button"
                    onClick={() => void handleRest()}
                    disabled={saving || chosen.length === 0}
                    className="rounded bg-indigo-600 px-2 py-1 text-white hover:bg-indigo-500 disabled:opacity-50"
                >
                    {saving ? "Resting..." : `Rest (${chosen.length})`}
                </button>
                <button
                    type="button"
                    onClick={onClose}
                    disabled={saving}
                    className="rounded border border-zinc-300 px-2 py-1 hover:bg-zinc-100 dark:border-zinc-700 dark:hover:bg-zinc-800"
                >
                    Close
                </button>
            </div>
        </section>
    );
}
