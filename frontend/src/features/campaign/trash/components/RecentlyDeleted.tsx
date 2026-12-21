import { useEffect, useState } from "react";
import { ChevronDown, ChevronRight, RotateCcw, Trash2 } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import { getDeletedItems, purgeDeletedItem, restoreDeletedItem } from "../services/trashApi";
import type { DeletedItem, RestoredItem } from "../types/trash";
import { goneIn, kindLabel } from "../utils/trash";

interface Props {
    campaignId: string;
    /** Changes when something may have been deleted. */
    refreshKey: number;
    /** Something came back: its list should load again. */
    onRestored: (item: RestoredItem) => void;
}

/** For the GM: NPCs, quests, locations and session log entries deleted in the last 30 days, to bring back. */
export default function RecentlyDeleted({ campaignId, refreshKey, onRestored }: Props) {
    const [open, setOpen] = useState(false);
    const [items, setItems] = useState<DeletedItem[] | null>(null);
    const [error, setError] = useState("");
    const [notice, setNotice] = useState("");
    const [busy, setBusy] = useState<string | null>(null);
    const [reload, setReload] = useState(0);

    useEffect(() => {
        if (!open) {
            return;
        }
        let cancelled = false;
        getDeletedItems(campaignId)
            .then(answer => {
                if (!cancelled) {
                    setItems(answer);
                    setError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load what was deleted."));
                }
            });
        return () => {
            cancelled = true;
        };
    }, [campaignId, open, refreshKey, reload]);

    const restore = async (item: DeletedItem) => {
        setBusy(item.id);
        setError("");
        try {
            const restored = await restoreDeletedItem(campaignId, item.id);
            setNotice(`${restored.title} is back.${restored.note ? ` ${restored.note}` : ""}`);
            onRestored(restored);
        } catch (err) {
            setError(getErrorMessage(err, "Could not bring it back."));
        } finally {
            setBusy(null);
            setReload(key => key + 1);
        }
    };

    const purge = async (item: DeletedItem) => {
        if (!window.confirm(`Delete ${item.title} for good? This cannot be undone.`)) {
            return;
        }
        setBusy(item.id);
        setError("");
        try {
            await purgeDeletedItem(campaignId, item.id);
            setNotice("");
        } catch (err) {
            setError(getErrorMessage(err, "Could not delete it."));
        } finally {
            setBusy(null);
            setReload(key => key + 1);
        }
    };

    const now = new Date();

    return (
        <div className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950">
            <button
                type="button"
                className="flex w-full items-center gap-2 text-left text-lg font-semibold text-zinc-900 dark:text-zinc-100"
                aria-expanded={open}
                onClick={() => setOpen(value => !value)}
            >
                {open ? <ChevronDown size={18} /> : <ChevronRight size={18} />}
                Recently deleted
            </button>
            {open && (
                <div className="mt-3 space-y-3 text-sm">
                    <p className="text-zinc-500">Deleted NPCs, quests, locations and sessions are kept here for 30 days. Only GMs see this.</p>
                    {notice && <p className="text-emerald-700 dark:text-emerald-400" role="status">{notice}</p>}
                    {error && <p className="text-red-600 dark:text-red-400">{error}</p>}
                    {!items ? (!error && <p className="text-zinc-500">Loading…</p>)
                        : items.length === 0 ? <p className="text-zinc-500">Nothing has been deleted lately.</p>
                        : (
                            <ul className="divide-y divide-zinc-200 dark:divide-zinc-800">
                                {items.map(item => (
                                    <li key={item.id} className="flex items-start justify-between gap-3 py-2">
                                        <div className="min-w-0">
                                            <p className="text-zinc-900 dark:text-zinc-100">
                                                <span className="mr-2 rounded bg-zinc-100 px-1.5 py-0.5 text-xs text-zinc-600 dark:bg-zinc-800 dark:text-zinc-300">
                                                    {kindLabel(item.kind)}
                                                </span>
                                                {item.title}
                                            </p>
                                            <p className="text-xs text-zinc-500">
                                                Deleted {item.deletedBy ? `by ${item.deletedBy} ` : ""}
                                                {new Date(item.deletedAt).toLocaleString(undefined, { dateStyle: "medium", timeStyle: "short" })}
                                                {" · "}{goneIn(item.keptUntil, now)}
                                            </p>
                                            {item.detail && <p className="text-xs text-zinc-500">{item.detail}</p>}
                                        </div>
                                        <div className="flex shrink-0 gap-1">
                                            <button
                                                type="button"
                                                className="flex items-center gap-1 rounded-md border border-zinc-300 px-2 py-1 text-xs text-zinc-700 hover:bg-zinc-100 disabled:opacity-50 dark:border-zinc-700 dark:text-zinc-200 dark:hover:bg-zinc-800"
                                                disabled={busy !== null}
                                                onClick={() => restore(item)}
                                            >
                                                <RotateCcw size={14} /> Restore
                                            </button>
                                            <button
                                                type="button"
                                                className="rounded-md p-1 text-zinc-500 hover:bg-zinc-100 hover:text-red-600 disabled:opacity-50 dark:hover:bg-zinc-800"
                                                aria-label={`Delete ${item.title} for good`}
                                                title="Delete for good"
                                                disabled={busy !== null}
                                                onClick={() => purge(item)}
                                            >
                                                <Trash2 size={14} />
                                            </button>
                                        </div>
                                    </li>
                                ))}
                            </ul>
                        )}
                </div>
            )}
        </div>
    );
}
