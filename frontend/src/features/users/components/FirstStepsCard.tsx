import { useState } from "react";
import { Link } from "react-router-dom";
import { Check, Circle, Compass, Dices, PartyPopper, Users } from "lucide-react";

import { getErrorMessage } from "../../../api/client";
import JoinCampaignForm from "../../campaign/components/JoinCampaignForm";
import SampleCampaignButton from "../../campaign/components/SampleCampaignButton";
import type { FirstSteps } from "../services/firstStepsApi";
import { isFinished, nextStep, STEP_TEXTS } from "../utils/firstSteps";

interface Props {
    first: FirstSteps;
    onJoined: () => void;
    onSkip: () => Promise<void>;
}

const heading = "text-lg font-semibold text-zinc-900 dark:text-zinc-100";

/** New people's checklist on the dashboard. It ticks itself off; what comes next has the button. */
export default function FirstStepsCard({ first, onJoined, onSkip }: Props) {
    const [error, setError] = useState("");
    const { gm, campaign, steps } = first;

    async function skip() {
        setError("");
        try {
            await onSkip();
        } catch (err) {
            setError(getErrorMessage(err, "Could not skip this."));
        }
    }

    const skipButton = (
        <button type="button" onClick={() => void skip()} className="shrink-0 text-sm text-zinc-500 hover:text-zinc-900 dark:hover:text-zinc-100">
            Skip
        </button>
    );
    const problem = error && <p role="alert" className="mt-3 text-sm text-red-500">{error}</p>;

    if (isFinished(first)) {
        return (
            <section aria-label="First steps" className="card flex items-center gap-4">
                <PartyPopper size={28} aria-hidden="true" className="shrink-0 text-indigo-500" />
                <div>
                    <h2 className={heading}>You&apos;re all set</h2>
                    <p className="text-sm text-zinc-500">{gm ? "Your table is ready to play." : "You're ready to play."} This list won&apos;t come back.</p>
                </div>
            </section>
        );
    }

    if (!campaign) {
        return (
            <section aria-label="First steps">
                <div className="mb-3 flex items-baseline justify-between gap-4">
                    <h2 className={heading}>How do you want to start?</h2>
                    {skipButton}
                </div>
                <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
                    <div className="card flex flex-col items-start">
                        <Dices size={24} aria-hidden="true" className="text-indigo-500" />
                        <h3 className="mt-3 font-semibold text-zinc-900 dark:text-zinc-100">I run the game</h3>
                        <p className="mb-4 mt-1 text-sm text-zinc-500">Create a campaign, then invite your players to it.</p>
                        <Link to="/campaigns#new" className="btn btn-primary mt-auto">Create a campaign</Link>
                    </div>
                    <div className="card">
                        <Users size={24} aria-hidden="true" className="text-indigo-500" />
                        <h3 className="mt-3 font-semibold text-zinc-900 dark:text-zinc-100">I&apos;m a player</h3>
                        <p className="mb-4 mt-1 text-sm text-zinc-500">Open the link your GM sent you, or enter its code here.</p>
                        <JoinCampaignForm onJoined={onJoined} />
                    </div>
                    <div className="card flex flex-col items-start md:col-span-2 xl:col-span-1">
                        <Compass size={24} aria-hidden="true" className="text-indigo-500" />
                        <h3 className="mt-3 font-semibold text-zinc-900 dark:text-zinc-100">Let me look around</h3>
                        <p className="mb-4 mt-1 text-sm text-zinc-500">A whole campaign, ready to play: maps, characters, secrets and a haunted bell.</p>
                        <SampleCampaignButton className="mt-auto" />
                    </div>
                </div>
                {problem}
            </section>
        );
    }

    const next = nextStep(first);
    const done = steps.filter(step => step.done).length;
    return (
        <section aria-label="First steps" className="card">
            <div className="flex items-baseline justify-between gap-4">
                <h2 className={heading}>First steps</h2>
                {skipButton}
            </div>
            <p className="break-words text-sm text-zinc-500">{done} of {steps.length} done · {campaign.name}</p>
            <div aria-hidden="true" className="mt-3 h-1.5 overflow-hidden rounded-full bg-zinc-200 dark:bg-zinc-800">
                <div className="h-full rounded-full bg-indigo-500" style={{ width: `${done / steps.length * 100}%` }} />
            </div>

            <ol className="mt-4 space-y-1">
                {steps.map(({ kind, done: ticked }) => {
                    const step = STEP_TEXTS[kind];
                    const isNext = kind === next;
                    return (
                        <li key={kind} className={`flex flex-wrap items-center gap-x-3 gap-y-2 rounded-lg px-3 py-2 ${isNext ? "bg-indigo-50 dark:bg-indigo-950/40" : ""}`}>
                            {ticked
                                ? <Check size={18} role="img" aria-label="Done:" className="shrink-0 text-emerald-500" />
                                : <Circle size={18} role="img" aria-label="To do:" className="shrink-0 text-zinc-400" />}
                            <div className="min-w-0 flex-1 basis-48">
                                {ticked
                                    ? <span className="text-zinc-500 line-through">{step.title}</span>
                                    : isNext
                                        ? <span className="font-medium text-zinc-900 dark:text-zinc-100">{step.title}</span>
                                        : <Link to={step.to(campaign)} className="text-zinc-700 hover:underline dark:text-zinc-300">{step.title}</Link>}
                                {isNext && <p className="text-sm text-zinc-500">{step.text}</p>}
                            </div>
                            {isNext && <Link to={step.to(campaign)} className="btn btn-sm btn-primary">{step.action}</Link>}
                        </li>
                    );
                })}
            </ol>
            {problem}
        </section>
    );
}
