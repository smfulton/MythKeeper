import { useState } from "react";
import { BellRing, Eye, FileText, Image as ImageIcon, MonitorPlay, Pencil, Plus, Trash2 } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import type { Handouts } from "../hooks/useHandouts";
import { deleteHandout, showHandoutAgain } from "../services/handoutApi";
import type { HandoutResponse } from "../types/handout";
import { isShown, whoHasIt } from "../utils/handouts";
import HandoutForm from "./HandoutForm";
import ShowHandoutForm from "./ShowHandoutForm";

interface Props {
    campaignId: string;
    canManage: boolean;
    data: Handouts;
    onOpen: (handout: HandoutResponse) => void;
    /** GMs with a table screen on: what covers it, and how to change that. */
    onScreen?: { id: string | null; show: (id: string | null) => Promise<void> };
}

const iconButton = `
    rounded p-1.5 text-zinc-500 hover:bg-zinc-100 hover:text-zinc-900
    dark:hover:bg-zinc-800 dark:hover:text-zinc-100
`;

/** The handouts this user has; GMs also add, change, show and delete them here. */
export default function HandoutList({ campaignId, canManage, data, onOpen, onScreen }: Props) {
    const { handouts, error, reload, seen } = data;
    const [adding, setAdding] = useState(false);
    const [open, setOpen] = useState<{ id: string; form: "edit" | "show" } | null>(null);
    const [notice, setNotice] = useState("");
    const [actionError, setActionError] = useState("");

    async function run(action: () => Promise<void>, fallback: string, done = "") {
        setActionError("");
        setNotice("");
        try {
            await action();
            setNotice(done);
            reload();
        } catch (err) {
            setActionError(getErrorMessage(err, fallback));
        }
    }

    function remove(handout: HandoutResponse) {
        if (window.confirm(`Delete the handout "${handout.title}"?${isShown(handout) ? " Players lose it too." : ""}`)) {
            void run(() => deleteHandout(campaignId, handout.id), "Could not delete the handout.");
        }
    }

    return (
        <div className="space-y-3">
            {canManage && (adding ? (
                <HandoutForm
                    campaignId={campaignId}
                    handout={null}
                    onSaved={saved => {
                        setAdding(false);
                        // Most are made to be shown: ask to whom right away.
                        setOpen({ id: saved.id, form: "show" });
                        reload();
                    }}
                    onCancel={() => setAdding(false)}
                />
            ) : (
                <button
                    type="button"
                    onClick={() => setAdding(true)}
                    className="btn btn-primary"
                >
                    <Plus size={16} /> New handout
                </button>
            ))}

            {(error || actionError) && <p className="text-sm text-red-500" role="alert">{actionError || error}</p>}
            {notice && <p className="text-sm text-emerald-600 dark:text-emerald-400" role="status">{notice}</p>}
            {!handouts && !error && <p className="text-sm text-zinc-500">Loading handouts...</p>}
            {handouts?.length === 0 && !adding && (
                <p className="text-sm text-zinc-500">
                    {canManage ? "No handouts yet. A letter, a wanted poster, a riddle: write it or upload a picture, then show it." : "Your GM hasn't shown you any handouts yet."}
                </p>
            )}

            <ul className="space-y-2">
                {handouts?.map(handout => (
                    <li key={handout.id} className="rounded-lg border border-zinc-200 p-2 dark:border-zinc-800">
                        <div className="flex items-center gap-1">
                            <button
                                type="button"
                                onClick={() => onOpen(handout)}
                                className="flex min-w-0 flex-1 items-center gap-3 rounded p-1 text-left hover:bg-zinc-50 dark:hover:bg-zinc-900"
                            >
                                <span className="text-zinc-400">{handout.imageId ? <ImageIcon size={18} /> : <FileText size={18} />}</span>
                                <span className="min-w-0 flex-1">
                                    <span className="flex items-center gap-2">
                                        <span className="truncate font-medium text-zinc-900 dark:text-zinc-100">{handout.title}</span>
                                        {!canManage && !seen.has(handout.id) && (
                                            <span className="rounded-full bg-indigo-600 px-2 py-0.5 text-xs text-white">New</span>
                                        )}
                                    </span>
                                    <span className="block truncate text-xs text-zinc-500">
                                        {whoHasIt(handout)}
                                        {handout.shownAt && ` · ${new Date(handout.shownAt).toLocaleDateString()}`}
                                    </span>
                                </span>
                            </button>
                            {canManage && (
                                <>
                                    {onScreen && (
                                        <button
                                            type="button"
                                            onClick={() => void run(
                                                () => onScreen.show(onScreen.id === handout.id ? null : handout.id),
                                                "Could not change the table screen.",
                                                onScreen.id === handout.id ? `"${handout.title}" is off the table screen.` : `"${handout.title}" is on the table screen.`)}
                                            aria-pressed={onScreen.id === handout.id}
                                            aria-label={onScreen.id === handout.id ? `Take ${handout.title} off the table screen` : `Show ${handout.title} on the table screen`}
                                            title={onScreen.id === handout.id ? "Take it off the table screen" : "Show on the table screen: everyone in the room sees it"}
                                            className={`${iconButton} ${onScreen.id === handout.id ? "ring-2 ring-indigo-500" : ""}`}
                                        >
                                            <MonitorPlay size={16} />
                                        </button>
                                    )}
                                    {isShown(handout) && (
                                        <button
                                            type="button"
                                            onClick={() => void run(() => showHandoutAgain(campaignId, handout.id), "Could not show the handout.", `"${handout.title}" opened again for the players who have it.`)}
                                            aria-label={`Show ${handout.title} again`}
                                            title="Show again: open it for everyone who has it"
                                            className={iconButton}
                                        >
                                            <BellRing size={16} />
                                        </button>
                                    )}
                                    <button
                                        type="button"
                                        onClick={() => setOpen(current => current?.id === handout.id && current.form === "show" ? null : { id: handout.id, form: "show" })}
                                        aria-label={`Choose who has ${handout.title}`}
                                        title="Choose who has it"
                                        className={iconButton}
                                    >
                                        <Eye size={16} />
                                    </button>
                                    <button type="button" onClick={() => setOpen({ id: handout.id, form: "edit" })} aria-label={`Edit ${handout.title}`} title="Edit" className={iconButton}>
                                        <Pencil size={16} />
                                    </button>
                                    <button type="button" onClick={() => remove(handout)} aria-label={`Delete ${handout.title}`} title="Delete" className={`${iconButton} hover:text-red-600`}>
                                        <Trash2 size={16} />
                                    </button>
                                </>
                            )}
                        </div>
                        {open?.id === handout.id && (open.form === "show" ? (
                            <ShowHandoutForm
                                campaignId={campaignId}
                                handout={handout}
                                onSaved={() => {
                                    setOpen(null);
                                    reload();
                                }}
                                onCancel={() => setOpen(null)}
                            />
                        ) : (
                            <div className="mt-3">
                                <HandoutForm
                                    campaignId={campaignId}
                                    handout={handout}
                                    onSaved={() => {
                                        setOpen(null);
                                        reload();
                                    }}
                                    onCancel={() => setOpen(null)}
                                />
                            </div>
                        ))}
                    </li>
                ))}
            </ul>
        </div>
    );
}
