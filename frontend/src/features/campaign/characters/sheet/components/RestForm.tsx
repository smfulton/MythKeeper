import { useEffect, useState, type ReactNode } from "react";

import { getErrorMessage } from "../../../../../api/client";
import { previewRest, takeRest } from "../services/sheetApi";
import type { SheetRecovery, SheetResponse, SheetRest } from "../types/sheet";
import { formatNumber } from "../utils/sheetMath";

interface Props {
    /** Whenever it changes, what the rest gives back is asked again. */
    sheet: SheetResponse;
    rest: SheetRest;
    onRested: (sheet: SheetResponse) => void;
    onCancel: () => void;
    /** Rolls that go with the rest, such as spending hit dice. */
    children?: ReactNode;
}

/** The same thing before and after the sheet changed. */
const keyOf = (change: SheetRecovery) => [change.field, change.column, change.row, change.label].join("|");

/** Shows what a rest gives back, to leave things out, and takes it. */
export default function RestForm({ sheet, rest, onRested, onCancel, children }: Props) {
    const { campaignId, characterId } = sheet;
    const [changes, setChanges] = useState<SheetRecovery[] | null>(null);
    const [skipped, setSkipped] = useState<ReadonlySet<string>>(new Set());
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");

    useEffect(() => {
        let cancelled = false;
        previewRest(campaignId, characterId, rest.key)
            .then(list => !cancelled && setChanges(list))
            .catch(err => !cancelled && setError(getErrorMessage(err, "Could not work out the rest.")));
        return () => {
            cancelled = true;
        };
    }, [campaignId, characterId, rest.key, sheet]);

    async function handleRest() {
        if (!changes) {
            return;
        }
        setError("");
        setSaving(true);
        try {
            const skip = changes.flatMap((change, index) => (skipped.has(keyOf(change)) ? [index] : []));
            onRested(await takeRest(sheet, rest.key, changes, skip));
        } catch (err) {
            setError(getErrorMessage(err, "Could not take the rest."));
            setSaving(false);
            // Someone may have changed the sheet: show what it gives back now.
            previewRest(campaignId, characterId, rest.key).then(setChanges).catch(() => undefined);
        }
    }

    function toggle(key: string) {
        setSkipped(current => {
            const next = new Set(current);
            if (!next.delete(key)) {
                next.add(key);
            }
            return next;
        });
    }

    return (
        <section
            aria-labelledby="rest-title"
            className="space-y-3 rounded-xl border border-zinc-200 bg-white p-4 shadow-sm sm:p-5 dark:border-zinc-800 dark:bg-zinc-950"
        >
            <h2 id="rest-title" className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">{rest.label}</h2>
            {children}
            {!changes && !error && <p className="text-sm text-zinc-500">Working out what it gives back...</p>}
            {changes?.length === 0 && <p className="text-sm text-zinc-500">There is nothing else to recover.</p>}
            {changes && changes.length > 0 && (
                <ul className="grid gap-x-4 sm:grid-cols-2">
                    {changes.map(change => {
                        const key = keyOf(change);
                        return (
                            <li key={key}>
                                <label className="flex items-center gap-2 py-1.5 text-sm text-zinc-900 dark:text-zinc-100">
                                    <input
                                        type="checkbox"
                                        checked={!skipped.has(key)}
                                        disabled={saving}
                                        onChange={() => toggle(key)}
                                        className="h-4 w-4 shrink-0 accent-indigo-600"
                                    />
                                    <span className="min-w-0 flex-1 break-words">{change.label}</span>
                                    <span className="shrink-0 tabular-nums">
                                        {formatNumber(change.from)} → <strong>{formatNumber(change.to)}</strong>
                                    </span>
                                </label>
                            </li>
                        );
                    })}
                </ul>
            )}
            {error && <p role="alert" className="text-sm text-red-500">{error}</p>}
            <div className="flex flex-wrap gap-2">
                <button
                    type="button"
                    onClick={handleRest}
                    disabled={saving || !changes?.some(change => !skipped.has(keyOf(change)))}
                    className="rounded-md bg-indigo-600 px-4 py-2 text-sm text-white hover:bg-indigo-500 disabled:opacity-50"
                >
                    {saving ? "Resting..." : `Take the ${rest.label.toLowerCase()}`}
                </button>
                <button
                    type="button"
                    onClick={onCancel}
                    disabled={saving}
                    className="rounded-md border border-zinc-300 px-4 py-2 text-sm text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
                >
                    Close
                </button>
            </div>
        </section>
    );
}
