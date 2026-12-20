import { useState } from "react";
import { Plus, X } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import { savePlannedSession, savePoll } from "../services/scheduleApi";
import { MAX_POLL_DATES, type PlannedSession, type SchedulePoll } from "../types/schedule";
import { fromLocalInput, toLocalInput, zoneName } from "../utils/schedule";

type Props = {
    campaignId: string;
    onSaved: () => void;
    onCancel: () => void;
} & (
    /** Null plans a new session. */
    | { kind: "session"; plan: PlannedSession | null }
    /** Null asks for new dates. */
    | { kind: "poll"; plan: SchedulePoll | null }
);

const inputClass = `
    mt-1 w-full rounded-lg border border-zinc-300 bg-white px-3 py-2 text-zinc-900
    dark:scheme-dark dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100
`;

/** Plans a session, or asks for dates; also changes one. Dates are typed in the GM's own time zone. */
export default function ScheduleForm(props: Props) {
    const { campaignId, kind, plan, onSaved, onCancel } = props;
    const isPoll = kind === "poll";
    const before = props.kind === "poll"
        ? props.plan?.options.map(option => option.startsAt) ?? []
        : props.plan ? [props.plan.startsAt] : [];

    const [title, setTitle] = useState(plan?.title ?? "Next session");
    const [dates, setDates] = useState(() => {
        const start = before.map(toLocalInput);
        return start.length > 0 ? start : isPoll ? ["", ""] : [""];
    });
    const [hours, setHours] = useState(String((plan?.durationMinutes ?? 240) / 60));
    const [place, setPlace] = useState(plan?.place ?? "");
    const [notes, setNotes] = useState(plan?.notes ?? "");
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");

    const moved = props.kind === "session" && props.plan !== null
        && dates[0] !== toLocalInput(props.plan.startsAt)
        && props.plan.answers.some(answer => answer.answer !== null);

    const setDate = (index: number, value: string) => setDates(current => current.map((date, at) => at === index ? value : date));

    async function submit(event: React.FormEvent) {
        event.preventDefault();
        // An untouched date goes back exactly as it came: the hour that a clock change repeats has two instants.
        const instants = dates.filter(date => date !== "")
            .map(date => before.find(iso => toLocalInput(iso) === date) ?? fromLocalInput(date));
        const complete = instants.filter(date => date !== null);
        if (complete.length < instants.length || complete.length < (isPoll ? 2 : 1)) {
            setError(isPoll ? "Offer at least 2 dates." : "Choose a date and time.");
            return;
        }
        const request = { title: title.trim(), durationMinutes: Math.round(Number(hours) * 60), place, notes };
        setBusy(true);
        setError("");
        try {
            await (isPoll
                ? savePoll(campaignId, plan?.id ?? null, request, complete)
                : savePlannedSession(campaignId, plan?.id ?? null, request, complete[0]));
            onSaved();
        } catch (err) {
            setError(getErrorMessage(err, "Could not save it."));
            setBusy(false);
        }
    }

    return (
        <form onSubmit={submit} className="space-y-3 rounded-lg border border-zinc-200 bg-zinc-50 p-4 text-sm dark:border-zinc-800 dark:bg-zinc-900">
            <label className="block">
                <span className="text-zinc-600 dark:text-zinc-400">Title</span>
                <input value={title} onChange={e => setTitle(e.target.value)} maxLength={150} required autoComplete="off" autoFocus className={inputClass} />
            </label>

            <fieldset>
                <legend className="text-zinc-600 dark:text-zinc-400">
                    {isPoll ? "Dates to choose from" : "Starts"} <span className="text-zinc-500">(your time, {zoneName()}; everyone sees their own)</span>
                </legend>
                {dates.map((date, index) => (
                    <div key={index} className="flex items-center gap-2">
                        <input
                            type="datetime-local"
                            value={date}
                            onChange={e => setDate(index, e.target.value)}
                            required={!isPoll}
                            aria-label={isPoll ? `Date ${index + 1}` : "Date and time"}
                            className={inputClass}
                        />
                        {isPoll && dates.length > 2 && (
                            <button
                                type="button"
                                onClick={() => setDates(current => current.filter((_, at) => at !== index))}
                                aria-label={`Remove date ${index + 1}`}
                                title="Remove"
                                className="rounded p-1 text-zinc-500 hover:bg-zinc-200 hover:text-red-600 dark:hover:bg-zinc-800"
                            >
                                <X size={16} />
                            </button>
                        )}
                    </div>
                ))}
                {isPoll && dates.length < MAX_POLL_DATES && (
                    <button
                        type="button"
                        onClick={() => setDates(current => [...current, ""])}
                        className="mt-2 flex items-center gap-1 text-indigo-600 hover:text-indigo-500 dark:text-indigo-400"
                    >
                        <Plus size={14} /> Another date
                    </button>
                )}
            </fieldset>
            {moved && <p role="status" className="text-amber-700 dark:text-amber-400">Moving it clears everyone&apos;s answers, and they are asked again.</p>}

            <div className="grid gap-3 sm:grid-cols-[8rem_1fr]">
                <label className="block">
                    <span className="text-zinc-600 dark:text-zinc-400">Hours</span>
                    <input type="number" value={hours} onChange={e => setHours(e.target.value)} min={0.25} max={24} step={0.25} required className={inputClass} />
                </label>
                <label className="block">
                    <span className="text-zinc-600 dark:text-zinc-400">Where (optional)</span>
                    <input value={place} onChange={e => setPlace(e.target.value)} maxLength={300} placeholder="An address, or a link to the call" autoComplete="off" className={inputClass} />
                </label>
            </div>
            <label className="block">
                <span className="text-zinc-600 dark:text-zinc-400">Notes (optional, everyone sees them)</span>
                <textarea value={notes} onChange={e => setNotes(e.target.value)} maxLength={2000} rows={2} className={inputClass} />
            </label>

            {error && <p className="text-red-500" role="alert">{error}</p>}
            <div className="flex justify-end gap-2">
                <button type="button" onClick={onCancel} disabled={busy} className="rounded-md px-3 py-2 text-zinc-600 hover:bg-zinc-200 dark:text-zinc-400 dark:hover:bg-zinc-800">
                    Cancel
                </button>
                <button type="submit" disabled={busy || !title.trim()} className="rounded-md bg-indigo-600 px-3 py-2 text-white hover:bg-indigo-500 disabled:opacity-50">
                    {busy ? "Saving…" : plan ? "Save" : isPoll ? "Ask the table" : "Plan it"}
                </button>
            </div>
        </form>
    );
}
