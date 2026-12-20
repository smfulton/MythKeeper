import { useState } from "react";

import { getErrorMessage } from "../../../../api/client";
import { addSafetyTopic, updateSafetyTopic } from "../services/safetyApi";
import { SAFETY_MAX_TEXT, type SafetyKind, type SafetyTopic } from "../types/safety";
import { SAFETY_KINDS } from "../utils/safety";

interface Props {
    campaignId: string;
    /** Null adds a new one. */
    topic: SafetyTopic | null;
    canManage: boolean;
    onSaved: () => void;
    onCancel: () => void;
}

/** Adds a line or veil; GMs also change one with it. */
export default function SafetyTopicForm({ campaignId, topic, canManage, onSaved, onCancel }: Props) {
    const [kind, setKind] = useState<SafetyKind>(topic?.kind ?? "LINE");
    const [text, setText] = useState(topic?.text ?? "");
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");

    async function submit(event: React.FormEvent) {
        event.preventDefault();
        setBusy(true);
        setError("");
        try {
            await (topic ? updateSafetyTopic(campaignId, topic.id, kind, text) : addSafetyTopic(campaignId, kind, text));
            onSaved();
        } catch (err) {
            setError(getErrorMessage(err, "Could not save it."));
            setBusy(false);
        }
    }

    return (
        <form onSubmit={submit} className="space-y-3 rounded-lg border border-zinc-200 bg-zinc-50 p-4 text-sm dark:border-zinc-800 dark:bg-zinc-900">
            <fieldset className="space-y-1">
                <legend className="sr-only">Line or veil</legend>
                {SAFETY_KINDS.map(option => (
                    <label key={option.kind} className="flex items-baseline gap-2">
                        <input type="radio" name="safety-kind" checked={kind === option.kind} onChange={() => setKind(option.kind)} />
                        <span><span className="font-medium">{option.one}</span> <span className="text-zinc-500">{option.meaning}</span></span>
                    </label>
                ))}
            </fieldset>
            <label className="block">
                <span className="text-zinc-600 dark:text-zinc-400">What is it about?</span>
                <input
                    value={text}
                    onChange={e => setText(e.target.value)}
                    maxLength={SAFETY_MAX_TEXT}
                    placeholder="Harm to children"
                    autoComplete="off"
                    autoFocus
                    className="mt-1 w-full rounded-lg border border-zinc-300 bg-white px-3 py-2 text-zinc-900 dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100"
                />
            </label>
            {error && <p className="text-red-500" role="alert">{error}</p>}
            <div className="flex items-center justify-end gap-2">
                <span className="mr-auto text-xs text-zinc-500">
                    {canManage
                        ? "Everyone at the table sees it at once."
                        : "Everyone sees it at once, but nobody is told who added it, not even your GM. Only a GM can change or delete it."}
                </span>
                <button type="button" onClick={onCancel} disabled={busy} className="rounded-md px-3 py-2 text-zinc-600 hover:bg-zinc-200 dark:text-zinc-400 dark:hover:bg-zinc-800">
                    Cancel
                </button>
                <button type="submit" disabled={busy || !text.trim()} className="rounded-md bg-indigo-600 px-3 py-2 text-white hover:bg-indigo-500 disabled:opacity-50">
                    {busy ? "Saving…" : topic ? "Save" : "Add"}
                </button>
            </div>
        </form>
    );
}
