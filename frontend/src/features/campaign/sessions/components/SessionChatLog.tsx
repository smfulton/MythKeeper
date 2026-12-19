import { useEffect, useMemo, useState } from "react";

import { getErrorMessage } from "../../../../api/client";
import LiveMessageItem from "../../live/components/LiveMessageItem";
import type { LiveMessageResponse } from "../../live/types/live";
import { mergeMessages } from "../../live/utils/tabletop";
import { getSessionChat } from "../services/sessionApi";
import type { LiveSessionPart, SessionChatResponse } from "../types/session";
import { groupByLiveSession } from "../utils/chatLog";

interface Props {
    campaignId: string;
    sessionId: string;
    myUsername: string;
    /** Messages of the running live session that arrived while this page is open. */
    incoming: LiveMessageResponse[];
    /** Changes when a live session starts or ends, or after a lost connection: loads the log again. */
    refreshKey: number;
}

function heading(part: LiveSessionPart | undefined, firstMessage: LiveMessageResponse): string {
    const date = new Date(part?.startedAt ?? firstMessage.createdAt)
        .toLocaleString(undefined, { year: "numeric", month: "short", day: "numeric", hour: "numeric", minute: "2-digit" });
    return part && !part.endedAt ? `${date} · live now` : date;
}

/** The chat, rolls and notes played live under a session log entry, newest page first. */
export default function SessionChatLog({ campaignId, sessionId, myUsername, incoming, refreshKey }: Props) {
    const [log, setLog] = useState<SessionChatResponse | null>(null);
    const [error, setError] = useState("");
    const [loadingOlder, setLoadingOlder] = useState(false);

    useEffect(() => {
        let cancelled = false;
        getSessionChat(campaignId, sessionId)
            .then(page => {
                if (!cancelled) {
                    setLog(page);
                    setError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load the chat log."));
                }
            });
        return () => {
            cancelled = true;
        };
    }, [campaignId, sessionId, refreshKey]);

    const groups = useMemo(
        () => log ? groupByLiveSession(mergeMessages(log.messages, incoming), log.liveSessions) : [],
        [log, incoming]
    );

    async function loadOlder() {
        if (!log || log.messages.length === 0) {
            return;
        }
        setLoadingOlder(true);
        try {
            const older = await getSessionChat(campaignId, sessionId, log.messages[0].id);
            setLog(current => current && {
                liveSessions: older.liveSessions,
                messages: mergeMessages(older.messages, current.messages),
                hasMore: older.hasMore
            });
            setError("");
        } catch (err) {
            setError(getErrorMessage(err, "Could not load earlier messages."));
        } finally {
            setLoadingOlder(false);
        }
    }

    return (
        <section aria-label="Chat log" className="mt-3 rounded-lg border border-zinc-200 bg-white dark:border-zinc-800 dark:bg-zinc-950">
            {error && <p className="p-3 text-sm text-red-500">{error}</p>}
            {!log && !error && <p className="p-3 text-sm text-zinc-500">Loading chat...</p>}
            {log && (
                <div tabIndex={0} aria-label="Messages" role="region" className="max-h-[32rem] space-y-4 overflow-y-auto p-3">
                    {log.hasMore && (
                        <button
                            type="button"
                            onClick={() => void loadOlder()}
                            disabled={loadingOlder}
                            className="w-full rounded-md border border-zinc-300 px-3 py-1.5 text-sm text-zinc-700 hover:bg-zinc-100 disabled:opacity-50 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
                        >
                            {loadingOlder ? "Loading..." : "Show earlier messages"}
                        </button>
                    )}
                    {groups.length === 0 && <p className="text-sm text-zinc-500">No messages you can read.</p>}
                    {groups.map(group => (
                        <div key={group.id}>
                            <h4 className="mb-2 border-b border-zinc-200 pb-1 text-xs font-medium text-zinc-500 dark:border-zinc-800">
                                {heading(group.part, group.messages[0])}
                            </h4>
                            <ol className="space-y-2">
                                {group.messages.map(message => (
                                    <LiveMessageItem
                                        key={message.id}
                                        message={message}
                                        mine={message.authorUsername === myUsername}
                                        myUsername={myUsername}
                                    />
                                ))}
                            </ol>
                        </div>
                    ))}
                </div>
            )}
        </section>
    );
}
