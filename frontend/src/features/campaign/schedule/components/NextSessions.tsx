import { useState } from "react";
import { Link } from "react-router-dom";

import { sectionPath } from "../../utils/campaignPaths";
import type { NextSession } from "../types/schedule";
import { ATTENDANCES, daysUntil, formatWhen } from "../utils/schedule";

/** The dashboard's next sessions, across every campaign. Answering happens on the campaign's schedule. */
export default function NextSessions({ sessions }: { sessions: NextSession[] }) {
    const [now] = useState(() => Date.now());

    return (
        <section aria-labelledby="next-sessions">
            <h2 id="next-sessions" className="mb-4 text-xl font-semibold text-zinc-900 dark:text-zinc-100">Next Sessions</h2>
            <ul className="space-y-2">
                {sessions.map(session => (
                    <li key={session.id}>
                        <Link
                            to={sectionPath({ id: session.campaignId, name: session.campaignName }, "schedule")}
                            className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1 rounded-xl border border-zinc-200 bg-white p-4 shadow-sm transition-colors hover:border-indigo-400 dark:border-zinc-800 dark:bg-zinc-900 dark:hover:border-indigo-500"
                        >
                            <span className="min-w-0">
                                <span className="block break-words font-semibold text-zinc-900 dark:text-zinc-100">
                                    {session.campaignName} <span className="font-normal text-zinc-500">· {session.title}</span>
                                </span>
                                <span className="block text-sm text-zinc-600 dark:text-zinc-400">
                                    <time dateTime={session.startsAt}>{formatWhen(session.startsAt, session.durationMinutes)}</time> · {daysUntil(session.startsAt, now)}
                                </span>
                            </span>
                            <span className={`text-sm ${session.answer ? "text-zinc-500" : "font-medium text-indigo-600 dark:text-indigo-400"}`}>
                                {ATTENDANCES.find(option => option.answer === session.answer)?.coming ?? "Are you coming?"}
                            </span>
                        </Link>
                    </li>
                ))}
            </ul>
        </section>
    );
}
