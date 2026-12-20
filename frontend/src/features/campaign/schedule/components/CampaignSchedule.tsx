import { useState } from "react";
import { CalendarPlus, Check, Pencil, Trash2 } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import { useSchedule } from "../hooks/useSchedule";
import {
    answerSession, cancelPlannedSession, deletePoll, getCalendarFile, pickPollDate, votePoll
} from "../services/scheduleApi";
import type { MemberAnswer, PlannedSession, SchedulePoll } from "../types/schedule";
import { daysUntil, formatWhen, linkOf, zoneName } from "../utils/schedule";
import { AnswerButtons, AnswerSummary } from "./AnswerButtons";
import ScheduleForm from "./ScheduleForm";

interface Props {
    campaignId: string;
    canManage: boolean;
    myUsername: string;
    /** Bumped by the workspace when the schedule or the members changed. */
    refreshKey: number;
}

const iconButton = `
    rounded p-1 text-zinc-500 hover:bg-zinc-100 hover:text-zinc-900 disabled:opacity-50
    dark:hover:bg-zinc-800 dark:hover:text-zinc-100
`;

const card = "space-y-3 rounded-lg border border-zinc-200 p-4 text-sm dark:border-zinc-800";

/** The next sessions and who is coming, and polls for a date. GMs plan; everyone answers for themself. */
export default function CampaignSchedule({ campaignId, canManage, myUsername, refreshKey }: Props) {
    const { schedule, loadedAt, error, reload } = useSchedule(campaignId, refreshKey);
    /** The id being changed, or "new-session" or "new-poll". */
    const [form, setForm] = useState<string | null>(null);
    const [busy, setBusy] = useState(false);
    const [actionError, setActionError] = useState("");

    const saved = () => {
        setForm(null);
        setActionError("");
        reload();
    };
    const close = () => setForm(null);

    /** Loads again also after an error: it is often that someone else changed it first. */
    async function act(action: () => Promise<void>, failed: string) {
        setBusy(true);
        setActionError("");
        try {
            await action();
        } catch (err) {
            setActionError(getErrorMessage(err, failed));
        } finally {
            setBusy(false);
            reload();
        }
    }

    const mine = (answers: MemberAnswer[]) => answers.find(answer => answer.username === myUsername)?.answer ?? null;

    function cancel(session: PlannedSession) {
        if (window.confirm(`Cancel "${session.title}" on ${formatWhen(session.startsAt, session.durationMinutes)}?`)) {
            void act(() => cancelPlannedSession(campaignId, session.id), "Could not cancel it.");
        }
    }

    function remove(poll: SchedulePoll) {
        if (window.confirm(`Delete the poll "${poll.title}" and its votes?`)) {
            void act(() => deletePoll(campaignId, poll.id), "Could not delete it.");
        }
    }

    async function download(session: PlannedSession) {
        setActionError("");
        try {
            const url = URL.createObjectURL(await getCalendarFile(campaignId, session.id));
            const link = document.createElement("a");
            link.href = url;
            link.download = `session-${session.startsAt.slice(0, 10)}.ics`;
            link.click();
            window.setTimeout(() => URL.revokeObjectURL(url), 10_000);
        } catch (err) {
            setActionError(getErrorMessage(err, "Could not get the calendar file."));
        }
    }

    return (
        <div className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950">
            <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Schedule</h2>
            <p className="mb-4 text-sm text-zinc-500">When you play next, and who is coming. Times are yours ({zoneName()}).</p>

            <div className="space-y-4">
                {(error || actionError) && <p className="text-sm text-red-500" role="alert">{actionError || error}</p>}
                {!schedule && !error && <p className="text-sm text-zinc-500">Loading the schedule...</p>}
                {schedule?.sessions.length === 0 && schedule.polls.length === 0 && (
                    <p className="text-sm text-zinc-500">Nothing planned yet.</p>
                )}

                {schedule?.sessions.map(session => form === session.id ? (
                    <ScheduleForm key={session.id} kind="session" plan={session} campaignId={campaignId} onSaved={saved} onCancel={close} />
                ) : (
                    <section key={session.id} aria-label={session.title} className={card}>
                        <div className="flex items-start gap-1">
                            <div className="min-w-0 flex-1">
                                <h3 className="break-words font-semibold text-zinc-900 dark:text-zinc-100">{session.title}</h3>
                                <p className="text-zinc-700 dark:text-zinc-300">
                                    <time dateTime={session.startsAt}>{formatWhen(session.startsAt, session.durationMinutes)}</time>
                                    <span className="text-zinc-500"> · {daysUntil(session.startsAt, loadedAt)}</span>
                                </p>
                            </div>
                            <button type="button" onClick={() => void download(session)} aria-label={`Add ${session.title} to my calendar`} title="Add to my calendar (.ics)" className={iconButton}>
                                <CalendarPlus size={16} />
                            </button>
                            {canManage && (
                                <>
                                    <button type="button" onClick={() => setForm(session.id)} aria-label={`Edit ${session.title}`} title="Edit" className={iconButton}>
                                        <Pencil size={16} />
                                    </button>
                                    <button type="button" disabled={busy} onClick={() => cancel(session)} aria-label={`Cancel ${session.title}`} title="Cancel the session" className={`${iconButton} hover:text-red-600`}>
                                        <Trash2 size={16} />
                                    </button>
                                </>
                            )}
                        </div>
                        <Details place={session.place} notes={session.notes} />
                        <AnswerButtons
                            question={`Are you coming to ${session.title}?`}
                            wording="coming"
                            mine={mine(session.answers)}
                            disabled={busy}
                            onAnswer={answer => void act(() => answerSession(campaignId, session, answer), "Could not save your answer.")}
                        />
                        <AnswerSummary answers={session.answers} />
                    </section>
                ))}

                {schedule?.polls.map(poll => form === poll.id ? (
                    <ScheduleForm key={poll.id} kind="poll" plan={poll} campaignId={campaignId} onSaved={saved} onCancel={close} />
                ) : (
                    <section key={poll.id} aria-label={`Poll: ${poll.title}`} className={card}>
                        <div className="flex items-start gap-1">
                            <div className="min-w-0 flex-1">
                                <h3 className="break-words font-semibold text-zinc-900 dark:text-zinc-100">{poll.title}</h3>
                                <p className="text-zinc-500">Which dates suit you? Answer each one.</p>
                            </div>
                            {canManage && (
                                <>
                                    <button type="button" onClick={() => setForm(poll.id)} aria-label={`Edit the poll ${poll.title}`} title="Edit" className={iconButton}>
                                        <Pencil size={16} />
                                    </button>
                                    <button type="button" disabled={busy} onClick={() => remove(poll)} aria-label={`Delete the poll ${poll.title}`} title="Delete the poll" className={`${iconButton} hover:text-red-600`}>
                                        <Trash2 size={16} />
                                    </button>
                                </>
                            )}
                        </div>
                        <Details place={poll.place} notes={poll.notes} />
                        <ul className="divide-y divide-zinc-200 dark:divide-zinc-800">
                            {poll.options.map(option => {
                                const when = formatWhen(option.startsAt, poll.durationMinutes);
                                const passed = Date.parse(option.startsAt) <= loadedAt;
                                return (
                                    <li key={option.id} className="space-y-2 py-3 last:pb-0">
                                        <div className="flex flex-wrap items-center gap-2">
                                            <time dateTime={option.startsAt} className={`mr-auto ${passed ? "text-zinc-500 line-through" : "text-zinc-800 dark:text-zinc-200"}`}>
                                                {when}
                                            </time>
                                            <AnswerButtons
                                                question={`Does ${when} suit you?`}
                                                wording="suits"
                                                mine={mine(option.answers)}
                                                disabled={busy || passed}
                                                onAnswer={answer => void act(() => votePoll(campaignId, poll.id, option.id, answer), "Could not save your answer.")}
                                            />
                                            {canManage && !passed && (
                                                <button
                                                    type="button"
                                                    disabled={busy}
                                                    onClick={() => void act(() => pickPollDate(campaignId, poll.id, option.id), "Could not pick this date.")}
                                                    aria-label={`Pick ${when}`}
                                                    title="Plan the session on this date and end the poll"
                                                    className="flex items-center gap-1 rounded-md bg-indigo-600 px-2.5 py-1 text-xs text-white hover:bg-indigo-500 disabled:opacity-50"
                                                >
                                                    <Check size={14} /> Pick
                                                </button>
                                            )}
                                        </div>
                                        <AnswerSummary answers={option.answers} />
                                    </li>
                                );
                            })}
                        </ul>
                    </section>
                ))}

                {canManage && schedule && (form === "new-session" ? (
                    <ScheduleForm key="new-session" kind="session" plan={null} campaignId={campaignId} onSaved={saved} onCancel={close} />
                ) : form === "new-poll" ? (
                    <ScheduleForm key="new-poll" kind="poll" plan={null} campaignId={campaignId} onSaved={saved} onCancel={close} />
                ) : (
                    <div className="flex flex-wrap gap-2 text-sm">
                        <button type="button" onClick={() => setForm("new-session")} className="rounded-md bg-indigo-600 px-3 py-2 text-white hover:bg-indigo-500">
                            Plan a session
                        </button>
                        <button type="button" onClick={() => setForm("new-poll")} className="rounded-md border border-zinc-300 px-3 py-2 hover:bg-zinc-100 dark:border-zinc-700 dark:hover:bg-zinc-800">
                            Ask which dates suit
                        </button>
                    </div>
                ))}
            </div>
        </div>
    );
}

function Details({ place, notes }: { place: string | null; notes: string | null }) {
    const link = place && linkOf(place);
    return (
        <>
            {place && (
                <p className="break-words text-zinc-600 dark:text-zinc-400">
                    Where: {link
                        ? <a href={link} target="_blank" rel="noopener noreferrer" className="text-indigo-600 underline hover:text-indigo-500 dark:text-indigo-400">{place}</a>
                        : place}
                </p>
            )}
            {notes && <p className="whitespace-pre-line break-words text-zinc-600 dark:text-zinc-400">{notes}</p>}
        </>
    );
}
