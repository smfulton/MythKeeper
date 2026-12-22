import { type FormEvent, useState } from "react";
import { ScrollText } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import { VISIBILITY_OPTIONS } from "../../types/visibility";
import type {
    GameSessionRequest,
    GameSessionResponse,
    SessionRecapResponse,
    Visibility
} from "../types/session";
import { recapStep } from "../utils/recap";

interface Props {
    /** Pass a session to edit it; omit to create a new one. */
    initial?: GameSessionResponse;
    onSubmit: (request: GameSessionRequest) => Promise<void>;
    onCancel: () => void;
    /** Drafts a summary from the public notes; only for an entry that was played live. */
    onDraft?: () => Promise<SessionRecapResponse>;
}

const inputClass = "field mt-1 w-full";

const labelText = "text-zinc-600 dark:text-zinc-400";

export default function SessionForm({ initial, onSubmit, onCancel, onDraft }: Props) {

    const [sessionNumber, setSessionNumber] = useState(initial ? String(initial.sessionNumber) : "");
    const [title, setTitle] = useState(initial?.title ?? "");
    const [playedOn, setPlayedOn] = useState(initial?.playedOn ?? "");
    const [visibility, setVisibility] = useState<Visibility>(initial?.visibility ?? "PUBLIC");
    const [summary, setSummary] = useState(initial?.summary ?? "");
    const [gmNotes, setGmNotes] = useState(initial?.gmNotes ?? "");
    // As the form opened: the list may reload behind it while notes arrive from the live table.
    const [base, setBase] = useState<Pick<GameSessionRequest, "baseSummary" | "baseGmNotes">>(initial ? { baseSummary: initial.summary ?? "", baseGmNotes: initial.gmNotes ?? "" } : {});
    const [submitting, setSubmitting] = useState(false);
    const [error, setError] = useState("");

    const [drafting, setDrafting] = useState(false);
    const [draftInfo, setDraftInfo] = useState("");

    async function fillFromNotes(draftSummary: () => Promise<SessionRecapResponse>) {
        setError("");
        setDraftInfo("");
        setDrafting(true);
        try {
            const recap = await draftSummary();
            const step = recapStep(recap, summary);
            if (step === "no-notes") {
                setDraftInfo("No public notes to draft from. Add some with /pubnote while playing live.");
                return;
            }
            if (step === "ask" && !window.confirm("Replace the summary in this form with a draft from the public notes? Nothing is saved until you save the session.")) {
                return;
            }
            setSummary(recap.draft);
            // The draft holds every note so far, so only lines added after it are kept on saving.
            setBase(current => ({ ...current, baseSummary: recap.currentSummary ?? "" }));
            setDraftInfo(`Drafted from ${recap.noteCount} ${recap.noteCount === 1 ? "note" : "notes"}. Edit it, then save the session.`);
        } catch (err) {
            setError(getErrorMessage(err, "Could not draft the summary."));
        } finally {
            setDrafting(false);
        }
    }

    async function handleSubmit(event: FormEvent) {
        event.preventDefault();
        setError("");
        setSubmitting(true);

        try {
            await onSubmit({
                sessionNumber: sessionNumber === "" ? null : Number(sessionNumber),
                title: title.trim(),
                playedOn: playedOn || null,
                summary,
                gmNotes,
                visibility,
                ...base
            });
        } catch (err) {
            setError(getErrorMessage(err, "Could not save the session."));
            setSubmitting(false);
        }
    }

    return (
        <form
            onSubmit={handleSubmit}
            className="space-y-3 rounded-lg border border-zinc-200 bg-zinc-50 p-4 dark:border-zinc-800 dark:bg-zinc-900"
        >
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-[7rem_1fr]">
                <label className="block text-sm">
                    <span className={labelText}>Number</span>
                    <input
                        type="number"
                        min={1}
                        max={9999}
                        value={sessionNumber}
                        placeholder="Next"
                        onChange={e => setSessionNumber(e.target.value)}
                        className={inputClass}
                    />
                </label>

                <label className="block text-sm">
                    <span className={labelText}>Title</span>
                    <input
                        value={title}
                        required
                        maxLength={150}
                        placeholder="The Road to Phandalin"
                        onChange={e => setTitle(e.target.value)}
                        className={inputClass}
                    />
                </label>
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <label className="block text-sm">
                    <span className={labelText}>Played on</span>
                    <input
                        type="date"
                        value={playedOn}
                        onChange={e => setPlayedOn(e.target.value)}
                        className={inputClass}
                    />
                </label>

                <label className="block text-sm">
                    <span className={labelText}>Visible to</span>
                    <select
                        value={visibility}
                        onChange={e => setVisibility(e.target.value as Visibility)}
                        className={inputClass}
                    >
                        {VISIBILITY_OPTIONS.map(option => (
                            <option key={option.value} value={option.value}>{option.label}</option>
                        ))}
                    </select>
                </label>
            </div>

            <label className="block text-sm">
                <span className={labelText}>Summary</span>
                <textarea
                    rows={5}
                    value={summary}
                    maxLength={50000}
                    placeholder="What happened this session?"
                    onChange={e => setSummary(e.target.value)}
                    className={inputClass}
                />
            </label>

            {onDraft && (
                <div className="flex flex-wrap items-center gap-2">
                    <button
                        type="button"
                        disabled={drafting || submitting}
                        onClick={() => void fillFromNotes(onDraft)}
                        className="btn btn-sm btn-secondary"
                    >
                        <ScrollText size={15} />
                        {drafting ? "Drafting..." : "Draft summary from public notes"}
                    </button>
                    <span role="status" className="text-sm text-zinc-500">{draftInfo}</span>
                </div>
            )}

            <label className="block text-sm">
                <span className={labelText}>GM notes (never shown to players)</span>
                <textarea
                    rows={3}
                    value={gmNotes}
                    maxLength={50000}
                    placeholder="Secrets, plans, things to follow up on"
                    onChange={e => setGmNotes(e.target.value)}
                    className={inputClass}
                />
            </label>

            {error && <p className="text-sm text-red-500">{error}</p>}

            <div className="flex gap-2">
                <button
                    type="submit"
                    disabled={submitting || title.trim().length === 0}
                    className="btn btn-primary"
                >
                    {submitting ? "Saving..." : initial ? "Save Session" : "Log Session"}
                </button>

                <button
                    type="button"
                    onClick={onCancel}
                    className="btn btn-secondary"
                >
                    Cancel
                </button>
            </div>
        </form>
    );
}
