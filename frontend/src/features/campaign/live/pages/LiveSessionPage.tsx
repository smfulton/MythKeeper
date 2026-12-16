import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from "react";
import { Link, useParams } from "react-router-dom";
import { CircleHelp, Radio, Send, Square } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import { useAuth } from "../../../../contexts/AuthContext";
import { usePageTitle } from "../../../../contexts/PageTitleContext";
import { getCampaign } from "../../services/campaignService";
import { canManageCampaign, type CampaignResponse } from "../../types/campaign";

import DiceTray from "../components/dice/DiceTray";
import LiveHelp from "../components/LiveHelp";
import LiveMessageItem from "../components/LiveMessageItem";
import { useLiveSocket, type LiveConnection } from "../hooks/useLiveSocket";
import { endLiveSession, getLiveState, getSpeakers, postLiveMessage, startLiveSession } from "../services/liveApi";
import type {
    LiveEvent,
    LiveMessageResponse,
    LiveStateResponse,
    RollMode,
    SpeakAs,
    SpeakerOption
} from "../types/live";

/** The "speak as" choice as one string: "USER", "CHARACTER:9" or "NPC:5". */
function speakerKey(option: { kind: string; id: number | null }): string {
    return option.id == null ? option.kind : `${option.kind}:${option.id}`;
}

/** Reads a per-user setting saved in the browser. */
function stored<T extends string>(key: string, fallback: T, allowed?: readonly T[]): T {
    const value = localStorage.getItem(key) as T | null;
    return value != null && (!allowed || allowed.includes(value)) ? value : fallback;
}

/** Adds messages, skipping ones already shown (a message can arrive both from the POST and the socket). */
function merge(existing: LiveMessageResponse[], incoming: LiveMessageResponse[]): LiveMessageResponse[] {
    const byId = new Map(existing.map(message => [message.id, message]));
    for (const message of incoming) {
        byId.set(message.id, message);
    }
    return [...byId.values()].sort((a, b) => a.id - b.id);
}

const CONNECTION_LABELS: Record<LiveConnection, { label: string; dot: string }> = {
    connecting: { label: "Connecting…", dot: "bg-amber-400" },
    connected: { label: "Live", dot: "bg-emerald-500" },
    disconnected: { label: "Reconnecting…", dot: "bg-red-500" }
};

export default function LiveSessionPage() {

    const { id } = useParams();
    const campaignId = Number(id);
    const { user } = useAuth();

    const [campaign, setCampaign] = useState<CampaignResponse | null>(null);
    const [state, setState] = useState<LiveStateResponse | null>(null);
    const [loadError, setLoadError] = useState("");
    const [reloadKey, setReloadKey] = useState(0);

    const [text, setText] = useState("");
    const [sendError, setSendError] = useState("");
    const [showHelp, setShowHelp] = useState(false);
    const [busy, setBusy] = useState(false);

    // Chat settings, remembered per campaign (speak as) or for everything (roll mode, advantage).
    const [speakers, setSpeakers] = useState<SpeakerOption[]>([]);
    const [speakKey, setSpeakKey] = useState<string>(() => stored<string>(`mk.live.speakAs.${campaignId}`, "USER"));
    const [rollMode, setRollMode] = useState<RollMode>(() => stored<RollMode>("mk.live.rollMode", "everyone", ["everyone", "gm", "self"]));
    const [showAdvantage, setShowAdvantage] = useState(() => stored("mk.live.showAdvantage", "true") === "true");

    useEffect(() => {
        localStorage.setItem(`mk.live.speakAs.${campaignId}`, speakKey);
        localStorage.setItem("mk.live.rollMode", rollMode);
        localStorage.setItem("mk.live.showAdvantage", String(showAdvantage));
    }, [campaignId, speakKey, rollMode, showAdvantage]);

    const sent = useRef<string[]>([]);
    const historyIndex = useRef(-1);
    const bottom = useRef<HTMLDivElement>(null);
    const input = useRef<HTMLInputElement>(null);

    usePageTitle(campaign ? `${campaign.name} · Live` : undefined);

    useEffect(() => {
        let cancelled = false;

        Promise.all([getCampaign(campaignId), getLiveState(campaignId), getSpeakers(campaignId)])
            .then(([campaignData, liveState, speakerOptions]) => {
                if (!cancelled) {
                    setCampaign(campaignData);
                    setState(liveState);
                    setSpeakers(speakerOptions);
                    setLoadError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setLoadError(getErrorMessage(err, "Could not open the live session."));
                }
            });

        return () => {
            cancelled = true;
        };
    }, [campaignId, reloadKey]);

    function handleEvent(event: LiveEvent) {
        if (event.type === "MESSAGE" && event.message) {
            const message = event.message;
            setState(current => current?.session?.id === message.liveSessionId
                ? { ...current, messages: merge(current.messages, [message]) }
                : current);
        } else {
            // Started or ended: reload to pick up the new state.
            setReloadKey(key => key + 1);
        }
    }

    // Reload on every (re)connect, to catch anything missed while offline.
    const connection = useLiveSocket(campaignId, handleEvent, () => setReloadKey(key => key + 1));

    const messageCount = state?.messages.length ?? 0;
    useEffect(() => {
        bottom.current?.scrollIntoView({ block: "end" });
    }, [messageCount]);

    const isGm = campaign ? canManageCampaign(campaign.role) : false;
    const session = state?.session ?? null;

    // A saved choice that no longer exists (a deleted character) falls back to yourself.
    const speaker = speakers.find(option => speakerKey(option) === speakKey) ?? speakers[0];
    const speakAs: SpeakAs | null = speaker && speaker.kind !== "USER" ? { kind: speaker.kind, id: speaker.id } : null;

    /** Posts a line; returns false when it failed (the error is shown). */
    async function send(value: string): Promise<boolean> {
        setSendError("");
        try {
            const message = await postLiveMessage(campaignId, value, speakAs);
            setState(current => current ? { ...current, messages: merge(current.messages, [message]) } : current);
            return true;
        } catch (err) {
            setSendError(getErrorMessage(err, "Could not send that."));
            return false;
        }
    }

    async function handleSend(event?: FormEvent) {
        event?.preventDefault();
        const typed = text;
        const value = typed.trim();
        if (!value) {
            return;
        }

        if (value.toLowerCase() === "/help") {
            setShowHelp(true);
            setText("");
            return;
        }

        // Clear the box right away so the next line can be typed (and sent) while this one is on its way.
        setText("");
        sent.current = [value, ...sent.current.filter(previous => previous !== value)].slice(0, 30);
        historyIndex.current = -1;
        const ok = await send(value);
        if (!ok) {
            // Give the text back to fix, unless something new was typed meanwhile.
            setText(current => (current === "" ? typed : current));
        }
        input.current?.focus();
    }

    /** Up and Down walk through what you sent before (handy for rerolling). */
    function handleKeyDown(event: KeyboardEvent<HTMLInputElement>) {
        if (event.key !== "ArrowUp" && event.key !== "ArrowDown") {
            return;
        }
        const history = sent.current;
        if (history.length === 0) {
            return;
        }
        event.preventDefault();
        const next = event.key === "ArrowUp"
            ? Math.min(historyIndex.current + 1, history.length - 1)
            : historyIndex.current - 1;
        historyIndex.current = Math.max(next, -1);
        setText(historyIndex.current === -1 ? "" : history[historyIndex.current]);
    }

    async function handleStart() {
        setBusy(true);
        setSendError("");
        try {
            setState(await startLiveSession(campaignId, null));
        } catch (err) {
            setSendError(getErrorMessage(err, "Could not start the live session."));
        } finally {
            setBusy(false);
        }
    }

    async function handleEnd() {
        if (!session || !window.confirm(`End the live session for Session ${session.sessionNumber}? Its notes stay in the session log.`)) {
            return;
        }
        setBusy(true);
        try {
            await endLiveSession(campaignId);
            setReloadKey(key => key + 1);
        } catch (err) {
            setSendError(getErrorMessage(err, "Could not end the live session."));
        } finally {
            setBusy(false);
        }
    }

    if (loadError) {
        return (
            <div className="p-6">
                <h1 className="text-xl font-semibold text-zinc-900 dark:text-zinc-100">{loadError}</h1>
                <Link to="/campaigns" className="mt-4 inline-block text-sm text-zinc-500 hover:text-zinc-900 dark:hover:text-zinc-100">
                    Return to campaigns
                </Link>
            </div>
        );
    }

    if (!campaign || !state) {
        return <div className="p-6 text-zinc-500">Loading live session...</div>;
    }

    const status = CONNECTION_LABELS[connection];

    return (
        <div className="mx-auto flex h-[calc(100vh-7rem)] w-full max-w-4xl flex-col gap-4 p-6">

            <div className="flex flex-wrap items-center gap-3">
                <Link to={`/campaigns/${campaignId}`} className="text-sm text-zinc-500 hover:text-zinc-900 dark:hover:text-zinc-100">
                    ← {campaign.name}
                </Link>
                <span className="ml-auto flex items-center gap-1.5 text-xs text-zinc-500" role="status">
                    <span className={`h-2 w-2 rounded-full ${status.dot}`} />
                    {status.label}
                </span>
            </div>

            {!session ? (
                <section className="rounded-xl border border-zinc-200 p-8 text-center dark:border-zinc-800">
                    <Radio className="mx-auto text-zinc-400" />
                    <h2 className="mt-2 text-lg font-semibold text-zinc-900 dark:text-zinc-100">No live session is running</h2>
                    {isGm ? (
                        <>
                            <p className="mt-1 text-sm text-zinc-500">
                                Start one for the next session, or pick an entry with <span className="font-medium">Play live</span> in
                                the campaign's session log.
                            </p>
                            <button
                                onClick={handleStart}
                                disabled={busy}
                                className="mt-4 rounded-md bg-indigo-600 px-4 py-2 text-white hover:bg-indigo-500 disabled:opacity-50"
                            >
                                {busy ? "Starting..." : "Start the next session"}
                            </button>
                        </>
                    ) : (
                        <p className="mt-1 text-sm text-zinc-500">This page updates by itself when your GM starts one.</p>
                    )}
                    {sendError && <p className="mt-3 text-sm text-red-500">{sendError}</p>}
                </section>
            ) : (
                <>
                    <section className="flex flex-wrap items-center gap-3">
                        <div className="min-w-0">
                            <p className="text-xs font-medium uppercase tracking-wide text-indigo-600 dark:text-indigo-400">
                                Session {session.sessionNumber} · live
                            </p>
                            <h2 className="text-xl font-semibold text-zinc-900 dark:text-zinc-100">{session.sessionTitle}</h2>
                        </div>
                        <div className="ml-auto flex gap-2">
                            <button
                                onClick={() => setShowHelp(shown => !shown)}
                                aria-expanded={showHelp}
                                className="flex items-center gap-1 rounded-md border border-zinc-300 px-3 py-1.5 text-sm dark:border-zinc-700"
                            >
                                <CircleHelp size={15} /> Commands
                            </button>
                            {isGm && (
                                <button
                                    onClick={handleEnd}
                                    disabled={busy}
                                    className="flex items-center gap-1 rounded-md bg-red-600 px-3 py-1.5 text-sm text-white hover:bg-red-500 disabled:opacity-50"
                                >
                                    <Square size={13} /> End session
                                </button>
                            )}
                        </div>
                    </section>

                    {showHelp && (
                        <LiveHelp
                            isGm={isGm}
                            onPick={command => { setText(command); input.current?.focus(); }}
                            showAdvantage={showAdvantage}
                            onShowAdvantageChange={setShowAdvantage}
                        />
                    )}

                    <ol
                        className="min-h-0 flex-1 space-y-2 overflow-y-auto rounded-xl border border-zinc-200 bg-zinc-50 p-4 dark:border-zinc-800 dark:bg-zinc-950"
                        aria-label="Live chat"
                        aria-live="polite"
                    >
                        {state.messages.map(message => (
                            <LiveMessageItem
                                key={message.id}
                                message={message}
                                mine={message.authorUsername === user?.username}
                                myUsername={user?.username}
                            />
                        ))}
                        <div ref={bottom} />
                    </ol>

                    <form onSubmit={handleSend} className="space-y-2">
                        <DiceTray
                            onRoll={command => void send(command)}
                            mode={rollMode}
                            onModeChange={setRollMode}
                            showAdvantage={showAdvantage}
                        />
                        <div className="flex gap-2">
                            {speakers.length > 1 && (
                                <select
                                    value={speaker ? speakerKey(speaker) : "USER"}
                                    onChange={e => setSpeakKey(e.target.value)}
                                    aria-label="Speak as"
                                    title="Speak as"
                                    className="max-w-40 shrink-0 rounded-md border border-zinc-300 bg-white px-2 text-sm text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100"
                                >
                                    {speakers.map(option => (
                                        <option key={speakerKey(option)} value={speakerKey(option)}>
                                            {option.kind === "USER" ? `${option.name} (you)` : option.kind === "NPC" ? `${option.name} (NPC)` : option.name}
                                        </option>
                                    ))}
                                </select>
                            )}
                            <input
                                ref={input}
                                value={text}
                                maxLength={2000}
                                onChange={e => { setText(e.target.value); setSendError(""); }}
                                onKeyDown={handleKeyDown}
                                placeholder="Chat, [[1d20+5]], or /roll 1d20+5 — /help for commands"
                                aria-label="Message or command"
                                autoFocus
                                className="w-full rounded-md border border-zinc-300 bg-white px-3 py-2 text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100"
                            />
                            <button
                                type="submit"
                                disabled={text.trim().length === 0}
                                aria-label="Send"
                                className="rounded-md bg-indigo-600 px-4 text-white hover:bg-indigo-500 disabled:opacity-50"
                            >
                                <Send size={16} />
                            </button>
                        </div>
                        {sendError && <p className="text-sm text-red-500">{sendError}</p>}
                    </form>
                </>
            )}
        </div>
    );
}
