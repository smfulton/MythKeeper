import { Dices, EyeOff, Lock, NotebookPen, ScrollText } from "lucide-react";

import type { LiveMessageResponse } from "../types/live";

interface Props {
    message: LiveMessageResponse;
    /** The current user wrote it. */
    mine: boolean;
}

function time(iso: string): string {
    return new Date(iso).toLocaleTimeString(undefined, { hour: "numeric", minute: "2-digit" });
}

/** "2d20kh1 [~3~, 17] + 5" with dropped dice struck through. */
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

function Author({ message, mine }: Props) {
    return (
        <span className={`font-medium ${mine ? "text-indigo-600 dark:text-indigo-400" : "text-zinc-900 dark:text-zinc-100"}`}>
            {message.authorName ?? "Someone"}
        </span>
    );
}

function Tag({ children, tone }: { children: React.ReactNode; tone: "amber" | "sky" | "zinc" | "violet" }) {
    const tones = {
        amber: "bg-amber-500/15 text-amber-700 dark:text-amber-400",
        sky: "bg-sky-500/15 text-sky-700 dark:text-sky-400",
        zinc: "bg-zinc-500/15 text-zinc-600 dark:text-zinc-400",
        violet: "bg-violet-500/15 text-violet-700 dark:text-violet-400"
    };
    return (
        <span className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[11px] font-medium ${tones[tone]}`}>
            {children}
        </span>
    );
}

export default function LiveMessageItem({ message, mine }: Props) {

    const stamp = <span className="text-[11px] text-zinc-400">{time(message.createdAt)}</span>;

    switch (message.kind) {
        case "SYSTEM":
            return (
                <li className="py-1 text-center text-xs italic text-zinc-500">
                    {message.text} {stamp}
                </li>
            );

        case "ROLL":
            return (
                <li className={`rounded-lg border p-3 ${message.audience === "GM"
                    ? "border-amber-500/40 bg-amber-500/5"
                    : "border-zinc-200 bg-white dark:border-zinc-800 dark:bg-zinc-900"}`}
                >
                    <div className="flex flex-wrap items-center gap-2 text-sm">
                        <Dices size={16} className="text-indigo-500" />
                        <Author message={message} mine={mine} />
                        <span className="text-zinc-500">rolled</span>
                        {message.text && <span className="font-medium text-zinc-800 dark:text-zinc-200">{message.text}</span>}
                        {message.audience === "GM" && <Tag tone="amber"><EyeOff size={11} /> GM roll</Tag>}
                        <span className="ml-auto">{stamp}</span>
                    </div>
                    <div className="mt-1 flex items-baseline gap-3">
                        <span className="text-2xl font-bold tabular-nums text-zinc-900 dark:text-zinc-100" aria-label="Total">
                            {message.rollTotal}
                        </span>
                        <span className="text-xs text-zinc-500">{message.rollExpression}</span>
                    </div>
                    {message.rollBreakdown && <Breakdown text={message.rollBreakdown} />}
                </li>
            );

        case "PRIVATE_NOTE":
            return (
                <li className="rounded-lg border border-dashed border-zinc-300 p-3 dark:border-zinc-700">
                    <div className="flex items-center gap-2">
                        <Tag tone="zinc"><Lock size={11} /> Private note · only you</Tag>
                        <span className="ml-auto">{stamp}</span>
                    </div>
                    <p className="mt-1 whitespace-pre-line text-sm text-zinc-700 dark:text-zinc-300">{message.text}</p>
                </li>
            );

        case "PUBLIC_NOTE":
            return (
                <li className="rounded-lg border border-sky-500/30 bg-sky-500/5 p-3">
                    <div className="flex flex-wrap items-center gap-2 text-sm">
                        <ScrollText size={15} className="text-sky-500" />
                        <Author message={message} mine={mine} />
                        <Tag tone="sky">Note · added to the session summary</Tag>
                        <span className="ml-auto">{stamp}</span>
                    </div>
                    <p className="mt-1 whitespace-pre-line text-sm text-zinc-700 dark:text-zinc-300">{message.text}</p>
                </li>
            );

        case "DM_NOTE":
            return (
                <li className="rounded-lg border border-violet-500/30 bg-violet-500/5 p-3">
                    <div className="flex flex-wrap items-center gap-2 text-sm">
                        <NotebookPen size={15} className="text-violet-500" />
                        <Author message={message} mine={mine} />
                        <Tag tone="violet"><EyeOff size={11} /> DM note · added to GM notes</Tag>
                        <span className="ml-auto">{stamp}</span>
                    </div>
                    <p className="mt-1 whitespace-pre-line text-sm text-zinc-700 dark:text-zinc-300">{message.text}</p>
                </li>
            );

        default:
            return (
                <li className="text-sm">
                    <div className="flex items-baseline gap-2">
                        <Author message={message} mine={mine} />
                        {stamp}
                    </div>
                    <p className="whitespace-pre-line break-words text-zinc-700 dark:text-zinc-300">{message.text}</p>
                </li>
            );
    }
}
