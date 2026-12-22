import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { ArrowRight, BookOpen, Compass, ScrollText, Users } from "lucide-react";

import { getErrorMessage } from "../../../api/client";
import CampaignPreviewList from "../../campaign/components/CampaignPreviewList";
import { getCampaigns } from "../../campaign/services/campaignService";
import type { CampaignResponse } from "../../campaign/types/campaign";
import NextSessions from "../../campaign/schedule/components/NextSessions";
import ConfirmEmailReminder from "../components/ConfirmEmailReminder";
import FirstStepsCard from "../components/FirstStepsCard";
import { getFirstSteps, hideFirstSteps, type FirstSteps } from "../services/firstStepsApi";
import { isFinished } from "../utils/firstSteps";
import { getSummary, type UserSummary } from "../services/userService";
import { sectionPath } from "../../campaign/utils/campaignPaths";

interface StatProps {
    label: string;
    value: number | null;
    icon: typeof BookOpen;
    /** Makes the whole tile a link when the stat has a page of its own. */
    to?: string;
}

function Stat({ label, value, icon: Icon, to }: StatProps) {
    const body = (
        <>
            <div className="flex items-center justify-between text-sm text-zinc-500">
                <span>{label}</span>
                <Icon size={18} aria-hidden="true" />
            </div>
            <p className="mt-2 text-3xl font-bold text-zinc-900 dark:text-zinc-100">
                {value ?? "–"}
            </p>
        </>
    );

    const tile = "card block";

    return to ? (
        <Link to={to} className={`${tile} transition-colors hover:border-indigo-400 dark:hover:border-indigo-500`}>
            {body}
        </Link>
    ) : (
        <div className={tile}>{body}</div>
    );
}

export default function Dashboard() {

    const [campaigns, setCampaigns] = useState<CampaignResponse[]>([]);
    const [summary, setSummary] = useState<UserSummary | null>(null);
    const [first, setFirst] = useState<FirstSteps | null>(null);
    const [error, setError] = useState("");
    // Bumping this loads everything again.
    const [reloadKey, setReloadKey] = useState(0);

    useEffect(() => {
        let cancelled = false;

        Promise.all([getCampaigns(), getSummary()])
            .then(([campaignData, summaryData]) => {
                if (!cancelled) {
                    setCampaigns(campaignData);
                    setSummary(summaryData);
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load your dashboard."));
                }
            });

        // The dashboard works without it.
        getFirstSteps()
            .then(loaded => {
                if (cancelled) {
                    return;
                }
                setFirst(loaded);
                if (isFinished(loaded)) {
                    // Shown as finished this once, then never again.
                    hideFirstSteps(true).catch(err => console.warn("Could not put the first steps away", err));
                }
            })
            .catch(err => console.warn("Could not load the first steps", err));

        return () => {
            cancelled = true;
        };
    }, [reloadKey]);

    const guide = first && !first.hidden ? first : null;
    // The guide offers to create or join one instead.
    const choosing = guide !== null && guide.campaign === null && campaigns.length === 0;

    return (
        <div className="mx-auto w-full max-w-7xl space-y-8 p-0 sm:p-6">

            <section>
                <h1 className="text-3xl font-bold text-zinc-900 dark:text-zinc-100">
                    {guide ? "Welcome" : "Welcome back"}
                </h1>
                <p className="mt-1 text-zinc-600 dark:text-zinc-400">
                    Manage your campaigns and adventures.
                </p>
            </section>

            {error && <p className="text-sm text-red-500">{error}</p>}

            <ConfirmEmailReminder />

            {guide && (
                <FirstStepsCard
                    first={guide}
                    onJoined={() => setReloadKey(key => key + 1)}
                    onSkip={async () => setFirst(await hideFirstSteps(true))}
                />
            )}

            {/* The guide says so already for its own campaign. */}
            {summary?.charactersToPick.filter(({ campaignId }) => guide?.gm !== false || guide.campaign?.id !== campaignId).map(({ campaignId, campaignName }) => (
                <Link
                    key={campaignId}
                    to={sectionPath({ id: campaignId, name: campaignName }, "characters")}
                    className="flex items-center justify-between gap-4 rounded-xl border border-indigo-300 bg-indigo-50 p-4 text-indigo-900 transition-colors hover:border-indigo-500 dark:border-indigo-800 dark:bg-indigo-950 dark:text-indigo-100"
                >
                    <span>Pick your character for <strong className="font-semibold">{campaignName}</strong></span>
                    <ArrowRight size={18} aria-hidden="true" className="shrink-0" />
                </Link>
            ))}

            {summary?.pollsToAnswer.map(({ id, campaignId, campaignName, title }) => (
                <Link
                    key={id}
                    to={sectionPath({ id: campaignId, name: campaignName }, "schedule")}
                    className="flex items-center justify-between gap-4 rounded-xl border border-indigo-300 bg-indigo-50 p-4 text-indigo-900 transition-colors hover:border-indigo-500 dark:border-indigo-800 dark:bg-indigo-950 dark:text-indigo-100"
                >
                    <span className="min-w-0 break-words">Which dates suit you for <strong className="font-semibold">{campaignName}</strong>? ({title})</span>
                    <ArrowRight size={18} aria-hidden="true" className="shrink-0" />
                </Link>
            ))}

            {summary && summary.nextSessions.length > 0 && <NextSessions sessions={summary.nextSessions} />}

            <div className="grid grid-cols-2 gap-3 sm:gap-6 lg:grid-cols-4">
                <Stat label="Campaigns" value={summary?.campaigns ?? null} icon={BookOpen} to="/campaigns" />
                <Stat label="Characters" value={summary?.characters ?? null} icon={Users} to="/characters" />
                <Stat label="Sessions" value={summary?.sessions ?? null} icon={ScrollText} />
                <Stat label="Active Quests" value={summary?.activeQuests ?? null} icon={Compass} />
            </div>

            {!choosing && <section>
                <div className="mb-4 flex items-center justify-between">
                    <h2 className="text-xl font-semibold text-zinc-900 dark:text-zinc-100">
                        Recent Campaigns
                    </h2>
                    <Link
                        to="/campaigns"
                        className="text-sm text-zinc-500 hover:text-zinc-900 dark:hover:text-zinc-100"
                    >
                        View All
                    </Link>
                </div>

                {campaigns.length > 0 ? (
                    <CampaignPreviewList campaigns={campaigns} />
                ) : (
                    <div className="rounded-xl border border-dashed border-zinc-300 p-6 text-center dark:border-zinc-700">
                        <p className="text-zinc-500">
                            You&apos;re not in any campaigns yet.{" "}
                            <Link to="/campaigns" className="text-indigo-600 hover:text-indigo-500 dark:text-indigo-400">
                                Create or join one
                            </Link>
                            .
                        </p>
                    </div>
                )}
            </section>}
        </div>
    );
}
