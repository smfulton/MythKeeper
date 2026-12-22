import { type FormEvent, useState } from "react";

import { getErrorMessage } from "../../../../api/client";
import type { CharacterSettings } from "../types/character";

interface Props {
    initial: CharacterSettings;
    onSubmit: (settings: CharacterSettings) => Promise<void>;
    onCancel: () => void;
}

type Toggle = "claimsNeedApproval" | "claimsLocked" | "playersCreate";

const toggles: { key: Toggle; label: string; hint: string }[] = [
    { key: "claimsNeedApproval", label: "I approve claims", hint: "A claim waits for you, unless you reserved the character for that player." },
    { key: "claimsLocked", label: "Lock claims", hint: "Players can't claim or release characters until you unlock this." },
    { key: "playersCreate", label: "Players can create their own characters", hint: "When off, they can only claim characters you made." }
];

/** GM: how players get characters in this campaign. */
export default function CharacterSettingsForm({ initial, onSubmit, onCancel }: Props) {

    const [settings, setSettings] = useState(initial);
    const [submitting, setSubmitting] = useState(false);
    const [error, setError] = useState("");

    async function handleSubmit(event: FormEvent) {
        event.preventDefault();
        setError("");
        setSubmitting(true);
        try {
            await onSubmit(settings);
        } catch (err) {
            setError(getErrorMessage(err, "Could not save the settings."));
            setSubmitting(false);
        }
    }

    return (
        <form
            onSubmit={handleSubmit}
            className="space-y-3 rounded-lg border border-zinc-200 bg-zinc-50 p-4 dark:border-zinc-800 dark:bg-zinc-900"
        >
            <label className="flex items-center justify-between gap-3 text-sm text-zinc-800 dark:text-zinc-200">
                Characters per player
                <input
                    type="number"
                    min={1}
                    max={20}
                    required
                    value={settings.maxPerPlayer}
                    onChange={event => setSettings({ ...settings, maxPerPlayer: Number(event.target.value) })}
                    className="field field-sm w-20"
                />
            </label>

            {toggles.map(({ key, label, hint }) => (
                <label key={key} className="flex items-start gap-3 text-sm">
                    <input
                        type="checkbox"
                        checked={settings[key]}
                        onChange={event => setSettings({ ...settings, [key]: event.target.checked })}
                        className="mt-0.5 size-4 accent-indigo-600"
                    />
                    <span>
                        <span className="block text-zinc-800 dark:text-zinc-200">{label}</span>
                        <span className="block text-xs text-zinc-500">{hint}</span>
                    </span>
                </label>
            ))}

            {error && <p className="text-sm text-red-500">{error}</p>}

            <div className="flex gap-2">
                <button
                    type="submit"
                    disabled={submitting}
                    className="btn btn-primary"
                >
                    {submitting ? "Saving..." : "Save Settings"}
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
