import { Link } from "react-router-dom";
import { Radio } from "lucide-react";

import type { CampaignResponse } from "../../types/campaign";
import { livePath } from "../../utils/campaignPaths";
import type { LiveSessionResponse } from "../types/live";

interface Props {
    campaign: CampaignResponse;
    session: LiveSessionResponse | null;
    canManage: boolean;
    starting: boolean;
    error: string;
    onStartNext: () => void;
}

/** Top of the campaign workspace: join the running live session, or (GM) start one. */
export default function LiveBanner({ campaign, session, canManage, starting, error, onStartNext }: Props) {

    if (!session && !canManage) {
        return null;
    }

    return (
        <section className={`flex flex-wrap items-center gap-3 rounded-xl border p-4 ${session
            ? "border-emerald-500/40 bg-emerald-500/5"
            : "border-zinc-200 dark:border-zinc-800"}`}
        >
            <Radio className={session ? "text-emerald-500" : "text-zinc-400"} size={20} />
            {session ? (
                <p className="text-sm text-zinc-700 dark:text-zinc-300">
                    <span className="font-semibold text-zinc-900 dark:text-zinc-100">
                        Session {session.sessionNumber}: {session.sessionTitle}
                    </span>{" "}
                    is live.
                </p>
            ) : (
                <p className="text-sm text-zinc-600 dark:text-zinc-400">
                    Playing now? Start a live session for chat, dice and notes, or use <span className="font-medium">Play live</span> on
                    a session log entry.
                </p>
            )}

            <div className="ml-auto">
                {session ? (
                    <Link
                        to={livePath(campaign)}
                        className="rounded-md bg-emerald-600 px-4 py-2 text-sm text-white hover:bg-emerald-500"
                    >
                        Join live session
                    </Link>
                ) : (
                    <button
                        onClick={onStartNext}
                        disabled={starting}
                        className="rounded-md bg-indigo-600 px-4 py-2 text-sm text-white hover:bg-indigo-500 disabled:opacity-50"
                    >
                        {starting ? "Starting..." : "Start the next session live"}
                    </button>
                )}
            </div>

            {error && <p className="w-full text-sm text-red-500">{error}</p>}
        </section>
    );
}
