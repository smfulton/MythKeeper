import { useState, type ReactNode } from "react";
import { MessageSquare, Pencil, Radio, Trash2 } from "lucide-react";

import ExpandableText from "../../components/ExpandableText";
import { GmNotes, GmOnlyBadge } from "../../components/GmOnly";

import { formatPlayedOn, type GameSessionResponse } from "../types/session";

interface Props {
    session: GameSessionResponse;
    onEdit: () => void;
    onDelete: () => void;
    /** Starts a live session for this entry; only offered to GMs, for public entries. */
    onPlayLive?: () => void;
    /** The chat log, rendered only while it's open. */
    chatLog: ReactNode;
}

export default function SessionCard({ session, onEdit, onDelete, onPlayLive, chatLog }: Props) {

    const [chatOpen, setChatOpen] = useState(false);

    return (
        <article id={`session-${session.id}`} className="rounded-lg bg-zinc-100 p-4 dark:bg-zinc-900">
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
                        <span className="mr-1"><GmOnlyBadge /></span>
                    )}

                    {session.editable && onPlayLive && session.visibility === "PUBLIC" && (
                        <button
                            onClick={onPlayLive}
                            title="Play this session live: chat, dice and notes"
                            className="mr-1 flex items-center gap-1 rounded-md border border-emerald-600/40 px-2 py-1 text-xs font-medium text-emerald-700 hover:bg-emerald-500/10 dark:text-emerald-400"
                        >
                            <Radio size={13} /> Play live
                        </button>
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

            <div className="mt-2">
                {session.summary
                    ? <ExpandableText text={session.summary} />
                    : <p className="text-sm italic text-zinc-400">No summary yet.</p>}
            </div>

            {session.gmNotes && <GmNotes notes={session.gmNotes} />}

            {session.playedLive && (
                <button
                    type="button"
                    onClick={() => setChatOpen(open => !open)}
                    aria-expanded={chatOpen}
                    className="mt-3 flex items-center gap-1.5 text-sm font-medium text-indigo-600 hover:text-indigo-500 dark:text-indigo-400"
                >
                    <MessageSquare size={15} />
                    {chatOpen ? "Hide chat log" : "Chat log"}
                </button>
            )}
            {session.playedLive && chatOpen && chatLog}
        </article>
    );
}
