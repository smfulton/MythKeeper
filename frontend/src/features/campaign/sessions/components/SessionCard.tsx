import { useState } from "react";
import { Lock, Pencil, Trash2 } from "lucide-react";

import { formatPlayedOn, type GameSessionResponse } from "../types/session";

interface Props {
    session: GameSessionResponse;
    onEdit: () => void;
    onDelete: () => void;
}

/** Summaries longer than this start collapsed. */
const PREVIEW_LENGTH = 280;

export default function SessionCard({ session, onEdit, onDelete }: Props) {

    const [expanded, setExpanded] = useState(false);

    const summary = session.summary ?? "";
    const long = summary.length > PREVIEW_LENGTH;
    const shownSummary = long && !expanded ? `${summary.slice(0, PREVIEW_LENGTH).trimEnd()}…` : summary;

    return (
        <article className="rounded-lg bg-zinc-100 p-4 dark:bg-zinc-900">
            <div className="flex items-start justify-between gap-3">
                <div className="min-w-0">
                    <p className="text-xs font-medium uppercase tracking-wide text-indigo-600 dark:text-indigo-400">
                        Session {session.sessionNumber}
                        {session.playedOn && (
                            <span className="ml-2 normal-case tracking-normal text-zinc-500">
                                {formatPlayedOn(session.playedOn)}
                            </span>
                        )}
                    </p>
                    <h3 className="mt-0.5 font-medium text-zinc-900 dark:text-zinc-100">
                        {session.title}
                    </h3>
                </div>

                <div className="flex shrink-0 items-center gap-1">
                    {session.visibility === "GM_ONLY" && (
                        <span className="mr-1 flex items-center gap-1 rounded-full bg-amber-500/15 px-2 py-0.5 text-xs font-medium text-amber-700 dark:text-amber-400">
                            <Lock size={12} />
                            GM only
                        </span>
                    )}

                    {session.editable && (
                        <>
                            <button
                                onClick={onEdit}
                                aria-label={`Edit session ${session.sessionNumber}`}
                                className="rounded p-1.5 text-zinc-500 hover:bg-zinc-200 hover:text-zinc-900 dark:hover:bg-zinc-800 dark:hover:text-zinc-100"
                            >
                                <Pencil size={16} />
                            </button>
                            <button
                                onClick={onDelete}
                                aria-label={`Delete session ${session.sessionNumber}`}
                                className="rounded p-1.5 text-zinc-500 hover:bg-red-500/10 hover:text-red-500"
                            >
                                <Trash2 size={16} />
                            </button>
                        </>
                    )}
                </div>
            </div>

            {summary ? (
                <div className="mt-2">
                    <p className="whitespace-pre-line text-sm text-zinc-600 dark:text-zinc-400">
                        {shownSummary}
                    </p>
                    {long && (
                        <button
                            onClick={() => setExpanded(value => !value)}
                            className="mt-1 text-xs font-medium text-indigo-600 hover:underline dark:text-indigo-400"
                        >
                            {expanded ? "Show less" : "Show more"}
                        </button>
                    )}
                </div>
            ) : (
                <p className="mt-2 text-sm italic text-zinc-400">No summary yet.</p>
            )}

            {session.gmNotes && (
                <div className="mt-3 rounded-md border border-amber-500/30 bg-amber-500/5 p-3">
                    <p className="flex items-center gap-1 text-xs font-medium text-amber-700 dark:text-amber-400">
                        <Lock size={12} />
                        GM notes
                    </p>
                    <p className="mt-1 whitespace-pre-line text-sm text-zinc-700 dark:text-zinc-300">
                        {session.gmNotes}
                    </p>
                </div>
            )}
        </article>
    );
}
