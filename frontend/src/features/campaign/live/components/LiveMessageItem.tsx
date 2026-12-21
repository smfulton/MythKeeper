import type { ReactNode } from "react";
import { Dices, EyeOff, Lock, MessageCircle, NotebookPen, ScrollText } from "lucide-react";

import RollView, { InlineRoll } from "./dice/RollView";
import type { DiceRoll, LiveMessageResponse } from "../types/live";

interface Props {
    message: LiveMessageResponse;
    /** The current user wrote it. */
    mine: boolean;
    /** The current user's username, to tell "whisper to you" from "whisper from you". */
    myUsername: string | undefined;
}

function time(iso: string): string {
    return new Date(iso).toLocaleTimeString(undefined, { hour: "numeric", minute: "2-digit" });
}

/** "2d20kh1 [~3~, 17] + 5" with dropped dice struck through: for messages from before drawn dice. */
function Breakdown({ text }: { text: string }) {
    const parts = text.split(/(~\d+~)/);
    return (
        <span className="font-mono text-xs text-zinc-500">
            {parts.map((part, index) =>
                /^~\d+~$/.test(part)
                    ? <s key={index} className="opacity-60">{part.slice(1, -1)}</s>
                    : <span key={index}>{part}</span>
            )}
        </span>
    );
}

/** The character or NPC name when speaking as one, with the real person in small print. */
function Speaker({ message, mine }: { message: LiveMessageResponse; mine: boolean }) {
    const tone = mine ? "text-indigo-600 dark:text-indigo-400" : "text-zinc-900 dark:text-zinc-100";
    if (message.speakerName) {
        return (
            <span className="inline-flex items-baseline gap-1">
                <span className={`font-semibold ${tone}`}>{message.speakerName}</span>
                <span className="text-[11px] text-zinc-500">({message.authorName ?? "deleted user"})</span>
            </span>
        );
    }
    return <span className={`font-medium ${tone}`}>{message.authorName ?? "Deleted user"}</span>;
}

function Tag({ children, tone }: { children: ReactNode; tone: "amber" | "sky" | "zinc" | "violet" | "rose" }) {
    const tones = {
        amber: "bg-amber-500/15 text-amber-700 dark:text-amber-400",
        sky: "bg-sky-500/15 text-sky-700 dark:text-sky-400",
        zinc: "bg-zinc-500/15 text-zinc-600 dark:text-zinc-400",
        violet: "bg-violet-500/15 text-violet-700 dark:text-violet-400",
        rose: "bg-rose-500/15 text-rose-700 dark:text-rose-400"
    };
    return (
        <span className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[11px] font-medium ${tones[tone]}`}>
            {children}
        </span>
    );
}

/** Chat text with each [[roll]] replaced by its result, in order. */
function TextWithRolls({ text, rolls }: { text: string; rolls: DiceRoll[] }) {
    const parts = text.split(/(\[\[.*?]])/);
    let next = 0;
    return (
        <>
            {parts.map((part, index) => {
                if (/^\[\[.*]]$/.test(part)) {
                    const roll = rolls[next++];
                    return roll ? <InlineRoll key={index} roll={roll} /> : <span key={index}>{part}</span>;
                }
                return <span key={index}>{part}</span>;
            })}
        </>
    );
}

/** How many of a roll command's rolls were typed as [[...]] in its label; they come last. */
function rollsInLabel(message: LiveMessageResponse, rolls: DiceRoll[]): number {
    const typed = message.text?.match(/\[\[.*?]]/g)?.length ?? 0;
    return typed < rolls.length ? typed : 0;
}

/** Who sees a chat line, when it isn't everyone. */
function AudienceTag({ message, myUsername }: { message: LiveMessageResponse; myUsername: string | undefined }) {
    if (message.audience === "WHISPER") {
        const toMe = message.recipientUsername === myUsername;
        return (
            <Tag tone="rose">
                <MessageCircle size={11} />
                {toMe ? "whispers to you" : `whisper to ${message.recipientName ?? "a deleted user"}`}
            </Tag>
        );
    }
    if (message.audience === "GM") {
        return <Tag tone="amber"><EyeOff size={11} /> to the GM</Tag>;
    }
    if (message.audience === "AUTHOR") {
        return <Tag tone="zinc"><Lock size={11} /> only you</Tag>;
    }
    return null;
}

export default function LiveMessageItem({ message, mine, myUsername }: Props) {

    const stamp = <span className="text-[11px] text-zinc-400">{time(message.createdAt)}</span>;
    const rolls = message.rollDetail?.rolls ?? [];

    switch (message.kind) {
        case "SYSTEM":
            return (
                <li className="py-1 text-center text-xs italic text-zinc-500">
                    {message.text} {stamp}
                </li>
            );

        case "ROLL": {
            const hidden = message.audience !== "TABLE";
            const main = rolls.slice(0, rolls.length - rollsInLabel(message, rolls));
            return (
                <li className={`rounded-lg border p-3 ${hidden
                    ? "border-amber-500/40 bg-amber-500/5"
                    : "border-zinc-200 bg-white dark:border-zinc-800 dark:bg-zinc-900"}`}
                >
                    <div className="flex flex-wrap items-center gap-2 text-sm">
                        <Dices size={16} className="text-indigo-500" />
                        <Speaker message={message} mine={mine} />
                        <span className="text-zinc-500">rolled</span>
                        {message.text && (
                            <span className="font-medium text-zinc-800 dark:text-zinc-200">
                                <TextWithRolls text={message.text} rolls={rolls.slice(main.length)} />
                            </span>
                        )}
                        {message.audience === "GM" && <Tag tone="amber"><EyeOff size={11} /> GM roll</Tag>}
                        {message.audience === "AUTHOR" && <Tag tone="zinc"><Lock size={11} /> only you</Tag>}
                        <span className="ml-auto">{stamp}</span>
                    </div>
                    {rolls.length > 0 ? (
                        <div className="mt-1.5 flex flex-wrap gap-2">
                            {main.map((roll, index) => <RollView key={index} roll={roll} />)}
                        </div>
                    ) : (
                        <>
                            {/* Messages from before drawn dice. */}
                            <div className="mt-1 flex items-baseline gap-3">
                                <span className="text-2xl font-bold tabular-nums text-zinc-900 dark:text-zinc-100" aria-label="Total">
                                    {message.rollTotal}
                                </span>
                                <span className="text-xs text-zinc-500">{message.rollExpression}</span>
                            </div>
                            {message.rollBreakdown && <Breakdown text={message.rollBreakdown} />}
                        </>
                    )}
                </li>
            );
        }

        case "EMOTE":
            return (
                <li className="text-sm italic text-zinc-700 dark:text-zinc-300">
                    <span className="mr-1">✦</span>
                    <Speaker message={message} mine={mine} />{" "}
                    <TextWithRolls text={message.text ?? ""} rolls={rolls} />{" "}
                    {stamp}
                </li>
            );

        case "PRIVATE_NOTE":
            return (
                <li className="rounded-lg border border-dashed border-zinc-300 p-3 dark:border-zinc-700">
                    <div className="flex items-center gap-2">
                        <Tag tone="zinc"><Lock size={11} /> Private note · only you</Tag>
                        <span className="ml-auto">{stamp}</span>
                    </div>
                    <p className="mt-1 whitespace-pre-line text-sm text-zinc-700 dark:text-zinc-300"><TextWithRolls text={message.text ?? ""} rolls={rolls} /></p>
                </li>
            );

        case "PUBLIC_NOTE":
            return (
                <li className="rounded-lg border border-sky-500/30 bg-sky-500/5 p-3">
                    <div className="flex flex-wrap items-center gap-2 text-sm">
                        <ScrollText size={15} className="text-sky-500" />
                        <Speaker message={message} mine={mine} />
                        <Tag tone="sky">Note · added to the session summary</Tag>
                        <span className="ml-auto">{stamp}</span>
                    </div>
                    <p className="mt-1 whitespace-pre-line text-sm text-zinc-700 dark:text-zinc-300"><TextWithRolls text={message.text ?? ""} rolls={rolls} /></p>
                </li>
            );

        case "DM_NOTE":
            return (
                <li className="rounded-lg border border-violet-500/30 bg-violet-500/5 p-3">
                    <div className="flex flex-wrap items-center gap-2 text-sm">
                        <NotebookPen size={15} className="text-violet-500" />
                        <Speaker message={message} mine={mine} />
                        <Tag tone="violet"><EyeOff size={11} /> DM note · added to GM notes</Tag>
                        <span className="ml-auto">{stamp}</span>
                    </div>
                    <p className="mt-1 whitespace-pre-line text-sm text-zinc-700 dark:text-zinc-300"><TextWithRolls text={message.text ?? ""} rolls={rolls} /></p>
                </li>
            );

        default: {
            const private_ = message.audience !== "TABLE";
            return (
                <li className={`text-sm ${private_ ? "rounded-lg border border-rose-500/30 bg-rose-500/5 p-2" : ""}`}>
                    <div className="flex flex-wrap items-baseline gap-2">
                        <Speaker message={message} mine={mine} />
                        <AudienceTag message={message} myUsername={myUsername} />
                        {stamp}
                    </div>
                    <p className="whitespace-pre-line break-words text-zinc-700 dark:text-zinc-300">
                        <TextWithRolls text={message.text ?? ""} rolls={rolls} />
                    </p>
                </li>
            );
        }
    }
}
