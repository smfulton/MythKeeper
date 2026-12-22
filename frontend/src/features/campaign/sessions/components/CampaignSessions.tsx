import { useEffect, useState } from "react";
import { Plus } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import EmptyState from "../../../../components/ui/EmptyState";
import { RECOVERABLE } from "../../trash/utils/trash";
import type { CampaignLive } from "../../live/hooks/useCampaignLive";
import type { LiveMessageResponse } from "../../live/types/live";
import SessionCard from "./SessionCard";
import SessionChatLog from "./SessionChatLog";
import SessionForm from "./SessionForm";
import {
    createSession,
    deleteSession,
    getSessionRecap,
    getSessions,
    updateSession
} from "../services/sessionApi";
import type { GameSessionRequest, GameSessionResponse } from "../types/session";

const NO_MESSAGES: LiveMessageResponse[] = [];

interface Props {
    /** Changes when sessions may have come back from Recently deleted. */
    refreshKey?: number;
    campaignId: string;
    /** OWNER or DM: may log, edit and delete sessions. */
    canManage: boolean;
    /** Starts a live session from an entry; left out while one is already running. */
    onPlayLive?: (session: GameSessionResponse) => void;
    myUsername: string;
    live: CampaignLive;
}

/** The session log inside a campaign workspace, newest session first. */
export default function CampaignSessions({ campaignId, canManage, onPlayLive, myUsername, live, refreshKey = 0 }: Props) {

    const [sessions, setSessions] = useState<GameSessionResponse[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [creating, setCreating] = useState(false);
    const [editingId, setEditingId] = useState<string | null>(null);

    // Bumping this re-runs the fetch effect after a create / update / delete.
    const [reloadKey, setReloadKey] = useState(0);
    const load = () => setReloadKey(key => key + 1);

    useEffect(() => {
        let cancelled = false;

        getSessions(campaignId)
            .then(data => {
                if (!cancelled) {
                    setSessions(data);
                    setError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load sessions."));
                }
            })
            .finally(() => {
                if (!cancelled) {
                    setLoading(false);
                }
            });

        return () => {
            cancelled = true;
        };
    }, [campaignId, reloadKey, live.entriesVersion, refreshKey]);

    async function handleCreate(request: GameSessionRequest) {
        await createSession(campaignId, request);
        setCreating(false);
        load();
    }

    async function handleUpdate(sessionId: string, request: GameSessionRequest) {
        await updateSession(campaignId, sessionId, request);
        setEditingId(null);
        load();
    }

    async function handleDelete(session: GameSessionResponse) {
        if (!window.confirm(`Delete session ${session.sessionNumber}, "${session.title}"? ${RECOVERABLE}${session.playedLive ? " Its chat log will be gone for good." : ""}`)) {
            return;
        }

        try {
            await deleteSession(campaignId, session.id);
            load();
        } catch (err) {
            setError(getErrorMessage(err, "Could not delete the session."));
        }
    }

    return (
        <div className="card">

            <div className="flex items-center justify-between">
                <div>
                    <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">
                        Sessions
                    </h2>
                    <p className="text-sm text-zinc-500">
                        {sessions.length} session{sessions.length !== 1 && "s"} logged
                    </p>
                </div>

                {canManage && !creating && (sessions.length > 0 || loading || error) && (
                    <button
                        onClick={() => {
                            setCreating(true);
                            setEditingId(null);
                        }}
                        className="btn btn-primary"
                    >
                        <Plus size={16} />
                        Log Session
                    </button>
                )}
            </div>

            <div className="mt-4 space-y-3">

                {creating && (
                    <SessionForm
                        onSubmit={handleCreate}
                        onCancel={() => setCreating(false)}
                    />
                )}

                {loading && <p className="text-sm text-zinc-500">Loading sessions...</p>}

                {error && <p className="text-sm text-red-500">{error}</p>}

                {!loading && !error && sessions.length === 0 && !creating && (
                    <EmptyState action={canManage && { label: "Log Session", onClick: () => setCreating(true) }}>
                        {canManage
                            ? "No sessions yet. Log your first session to start the campaign's story."
                            : "No sessions have been shared yet."}
                    </EmptyState>
                )}

                {sessions.map(session =>
                    editingId === session.id ? (
                        <SessionForm
                            key={session.id}
                            initial={session}
                            onSubmit={request => handleUpdate(session.id, request)}
                            onCancel={() => setEditingId(null)}
                            onDraft={session.playedLive ? () => getSessionRecap(campaignId, session.id) : undefined}
                        />
                    ) : (
                        <SessionCard
                            key={session.id}
                            session={session}
                            onEdit={() => {
                                setEditingId(session.id);
                                setCreating(false);
                            }}
                            onDelete={() => handleDelete(session)}
                            onPlayLive={onPlayLive ? () => onPlayLive(session) : undefined}
                            chatLog={
                                <SessionChatLog
                                    campaignId={campaignId}
                                    sessionId={session.id}
                                    myUsername={myUsername}
                                    incoming={live.session?.gameSessionId === session.id ? live.messages : NO_MESSAGES}
                                    refreshKey={live.chatVersion}
                                />
                            }
                        />
                    )
                )}
            </div>
        </div>
    );
}
