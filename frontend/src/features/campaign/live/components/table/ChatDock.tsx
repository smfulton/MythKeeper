import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from "react";
import { ChevronDown, CircleHelp, Maximize2, MessageSquare, Minimize2, Send } from "lucide-react";

import DiceTray from "../dice/DiceTray";
import LiveHelp from "../LiveHelp";
import LiveMessageItem from "../LiveMessageItem";
import { stored, useStoredFlag } from "../../utils/storage";
import type { LiveMessageResponse, RollMode, SpeakAs, SpeakerOption } from "../../types/live";

/** The "speak as" choice as one string: "USER", "CHARACTER:9" or "NPC:5". */
function speakerKey(option: { kind: string; id: string | null }): string {
    return option.id == null ? option.kind : `${option.kind}:${option.id}`;
}

interface Props {
    campaignId: string;
    messages: LiveMessageResponse[];
    myUsername?: string;
    isGm: boolean;
    speakers: SpeakerOption[];
    /** Posts a line; resolves to an error message, or null when it was sent. */
    onSend: (text: string, speakAs: SpeakAs | null) => Promise<string | null>;
    open: boolean;
    onOpenChange: (open: boolean) => void;
    /** Messages that arrived while the dock was closed. */
    unread: number;
}

/**
 * Chat in the bottom-right corner of the tabletop: messages, the dice tray, "speak as" and
 * the input. It closes to a small bar with an unread count, and can be made wider; both are
 * remembered.
 */
export default function ChatDock({ campaignId, messages, myUsername, isGm, speakers, onSend, open, onOpenChange, unread }: Props) {
    const [text, setText] = useState("");
    const [error, setError] = useState("");
    const [showHelp, setShowHelp] = useState(false);
    const [wide, setWide] = useStoredFlag("mk.live.chatWide", false);

    // Chat settings, remembered per campaign (speak as) or for everything (roll mode, advantage).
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

    const lastId = messages.length > 0 ? messages[messages.length - 1].id : null;
    useEffect(() => {
        if (open) {
            bottom.current?.scrollIntoView({ block: "end" });
        }
    }, [lastId, open]);

    // A saved choice that no longer exists (a deleted character) falls back to yourself.
    const speaker = speakers.find(option => speakerKey(option) === speakKey) ?? speakers[0];
    const speakAs: SpeakAs | null = speaker && speaker.kind !== "USER" ? { kind: speaker.kind, id: speaker.id } : null;

    async function send(value: string): Promise<boolean> {
        setError("");
        const problem = await onSend(value, speakAs);
        if (problem) {
            setError(problem);
            return false;
        }
        return true;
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
        if (!(await send(value))) {
            // Give the text back to fix, unless something new was typed meanwhile.
            setText(current => (current === "" ? typed : current));
        }
        input.current?.focus();
    }

    /** Up and Down walk through what you sent before (handy for rerolling); Esc closes help. */
    function handleKeyDown(event: KeyboardEvent<HTMLInputElement>) {
        if (event.key === "Escape") {
            setShowHelp(false);
            input.current?.blur();
            return;
        }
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

    if (!open) {
        return (
            <button
                type="button"
                onClick={() => onOpenChange(true)}
                title="Open chat ( C )"
                className="absolute bottom-3 right-3 z-20 flex items-center gap-2 rounded-full border border-zinc-200 bg-white px-4 py-2 text-sm font-medium text-zinc-900 shadow-lg hover:bg-zinc-50 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100 dark:hover:bg-zinc-800"
            >
                <MessageSquare size={16} />
                Chat
                {unread > 0 && (
                    <span className="rounded-full bg-indigo-600 px-1.5 text-xs text-white" aria-label={`${unread} unread`}>
                        {unread > 99 ? "99+" : unread}
                    </span>
                )}
            </button>
        );
    }

    const iconButton = "rounded p-1 text-zinc-500 hover:bg-zinc-100 hover:text-zinc-900 dark:hover:bg-zinc-800 dark:hover:text-zinc-100";

    return (
        <section
            aria-label="Chat and dice"
            className={`absolute inset-x-2 bottom-2 z-20 flex max-h-[70%] flex-col rounded-xl border border-zinc-200 bg-white/95 shadow-2xl backdrop-blur
                dark:border-zinc-700 dark:bg-zinc-950/95 sm:inset-x-auto sm:bottom-3 sm:right-3 sm:max-h-[calc(100%-1.5rem)]
                ${wide ? "sm:w-[36rem]" : "sm:w-96"}`}
        >
            <header className="flex items-center gap-1 border-b border-zinc-200 px-3 py-1.5 dark:border-zinc-800">
                <MessageSquare size={15} className="text-zinc-500" />
                <span className="text-sm font-semibold text-zinc-900 dark:text-zinc-100">Chat</span>
                <div className="ml-auto flex items-center gap-0.5">
                    <button
                        type="button"
                        onClick={() => setShowHelp(shown => !shown)}
                        aria-expanded={showHelp}
                        aria-label="Commands"
                        title="Commands"
                        className={iconButton}
                    >
                        <CircleHelp size={15} />
                    </button>
                    <button
                        type="button"
                        onClick={() => setWide(value => !value)}
                        aria-label={wide ? "Make chat narrower" : "Make chat wider"}
                        title={wide ? "Narrower" : "Wider"}
                        className={`${iconButton} hidden sm:block`}
                    >
                        {wide ? <Minimize2 size={15} /> : <Maximize2 size={15} />}
                    </button>
                    <button
                        type="button"
                        onClick={() => onOpenChange(false)}
                        aria-label="Close chat ( C )"
                        title="Close chat ( C )"
                        className={iconButton}
                    >
                        <ChevronDown size={16} />
                    </button>
                </div>
            </header>

            {showHelp && (
                <div className="max-h-56 overflow-y-auto border-b border-zinc-200 p-2 dark:border-zinc-800">
                    <LiveHelp
                        isGm={isGm}
                        onPick={command => { setText(command); setShowHelp(false); input.current?.focus(); }}
                        showAdvantage={showAdvantage}
                        onShowAdvantageChange={setShowAdvantage}
                    />
                </div>
            )}

            <ol className="h-72 min-h-24 flex-1 space-y-2 overflow-y-auto p-3" aria-label="Live chat" aria-live="polite">
                {messages.map(message => (
                    <LiveMessageItem
                        key={message.id}
                        message={message}
                        mine={message.authorUsername === myUsername}
                        myUsername={myUsername}
                    />
                ))}
                <div ref={bottom} />
            </ol>

            <form onSubmit={handleSend} className="space-y-2 border-t border-zinc-200 p-2 dark:border-zinc-800">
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
                            className="max-w-32 shrink-0 rounded-md border border-zinc-300 bg-white px-1 text-sm text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100"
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
                        onChange={e => { setText(e.target.value); setError(""); }}
                        onKeyDown={handleKeyDown}
                        placeholder="Chat, [[1d20+5]], /roll — /help"
                        aria-label="Message or command"
                        className="min-w-0 flex-1 rounded-md border border-zinc-300 bg-white px-3 py-2 text-sm text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100"
                    />
                    <button
                        type="submit"
                        disabled={text.trim().length === 0}
                        aria-label="Send"
                        className="rounded-md bg-indigo-600 px-3 text-white hover:bg-indigo-500 disabled:opacity-50"
                    >
                        <Send size={16} />
                    </button>
                </div>
                {error && <p className="text-sm text-red-500">{error}</p>}
            </form>
        </section>
    );
}
