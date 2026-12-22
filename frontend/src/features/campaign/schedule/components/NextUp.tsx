import { Link } from "react-router-dom";
import { ArrowRight } from "lucide-react";

import { sectionPath } from "../../utils/campaignPaths";
import { useSchedule } from "../hooks/useSchedule";
import type { MemberAnswer } from "../types/schedule";
import { ATTENDANCES, daysUntil, formatWhen } from "../utils/schedule";

interface Props {
    campaign: { id: string; name: string };
    myUsername: string;
    /** Changes when the schedule did. */
    refreshKey: number;
}

const row = "flex flex-wrap items-center justify-between gap-x-4 gap-y-1 rounded-lg border p-3 transition-colors hover:border-indigo-400 dark:hover:border-indigo-500";

/** The next session and the polls I haven't answered. Everything else about dates is on the schedule. */
export default function NextUp({ campaign, myUsername, refreshKey }: Props) {
    const { schedule, loadedAt, error } = useSchedule(campaign.id, refreshKey);
    const link = sectionPath(campaign, "schedule");

    const mine = (answers: MemberAnswer[]) => answers.find(answer => answer.username === myUsername)?.answer ?? null;
    const next = schedule?.sessions[0];
    const polls = schedule?.polls.filter(poll => poll.options.every(option => mine(option.answers) === null)) ?? [];
    const answer = next ? mine(next.answers) : null;

    return (
        <section aria-labelledby="next-up" className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950">
            <div className="mb-3 flex items-center justify-between gap-2">
                <h2 id="next-up" className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Next session</h2>
                <Link to={link} className="text-sm text-indigo-600 hover:text-indigo-500 dark:text-indigo-400">Schedule</Link>
            </div>
            {error && <p className="text-sm text-red-600 dark:text-red-400">{error}</p>}
            {!schedule && !error && <p className="text-sm text-zinc-500">Loading…</p>}
            <div className="space-y-2">
                {next && (
                    <Link to={link} className={`${row} border-zinc-200 dark:border-zinc-800`}>
                        <span className="min-w-0">
                            <span className="block break-words font-medium text-zinc-900 dark:text-zinc-100">{next.title}</span>
                            <span className="block text-sm text-zinc-600 dark:text-zinc-400">
                                <time dateTime={next.startsAt}>{formatWhen(next.startsAt, next.durationMinutes)}</time> · {daysUntil(next.startsAt, loadedAt)}
                                {next.place && ` · ${next.place}`}
                            </span>
                        </span>
                        <span className={`text-sm ${answer ? "text-zinc-500" : "font-medium text-indigo-600 dark:text-indigo-400"}`}>
                            {ATTENDANCES.find(option => option.answer === answer)?.coming ?? "Are you coming?"}
                        </span>
                    </Link>
                )}
                {schedule && !next && <p className="text-sm text-zinc-500">Nothing planned yet.</p>}
                {polls.map(poll => (
                    <Link key={poll.id} to={link} className={`${row} border-indigo-300 bg-indigo-50 text-sm text-indigo-900 dark:border-indigo-800 dark:bg-indigo-950 dark:text-indigo-100`}>
                        <span className="min-w-0 break-words">Which dates suit you for {poll.title}?</span>
                        <ArrowRight size={16} aria-hidden="true" className="shrink-0" />
                    </Link>
                ))}
            </div>
        </section>
    );
}
