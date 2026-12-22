import { useState, type FormEvent } from "react";
import { useNavigate } from "react-router-dom";

import { getErrorMessage } from "../../../api/client";
import { deleteCampaign, updateCampaign } from "../services/campaignService";
import type { CampaignResponse } from "../types/campaign";

interface Props {
    campaign: CampaignResponse;
    onSaved: (campaign: CampaignResponse) => void;
}

const inputClass = `
    mt-1 w-full rounded-md border border-zinc-300 bg-white px-3 py-2 text-zinc-900
    dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100
`;

const labelClass = "block text-sm font-medium text-zinc-700 dark:text-zinc-300";

/** What the campaign is called and is about; its owner can also delete it here. */
export default function CampaignDetailsForm({ campaign, onSaved }: Props) {
    const navigate = useNavigate();
    const [name, setName] = useState(campaign.name);
    const [system, setSystem] = useState(campaign.system ?? "");
    const [description, setDescription] = useState(campaign.description ?? "");
    const [initiativeEnabled, setInitiativeEnabled] = useState(campaign.initiativeEnabled);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");

    const changed = name !== campaign.name || system !== (campaign.system ?? "") || description !== (campaign.description ?? "")
        || initiativeEnabled !== campaign.initiativeEnabled;

    function show(data: CampaignResponse) {
        setName(data.name);
        setSystem(data.system ?? "");
        setDescription(data.description ?? "");
        setInitiativeEnabled(data.initiativeEnabled);
        setError("");
    }

    async function save(event: FormEvent) {
        event.preventDefault();
        setSaving(true);
        setError("");
        try {
            const updated = await updateCampaign(campaign.id, { name: name.trim(), system, description, initiativeEnabled });
            show(updated);
            onSaved(updated);
        } catch (err) {
            setError(getErrorMessage(err, "Could not save changes."));
        } finally {
            setSaving(false);
        }
    }

    async function remove() {
        const confirmed = window.confirm(
            `Delete "${campaign.name}"? This removes its members, invites, characters, sessions, schedule, loot, quests, NPCs and locations and cannot be undone.`
        );
        if (!confirmed) {
            return;
        }
        try {
            await deleteCampaign(campaign.id);
            navigate("/campaigns", { replace: true });
        } catch (err) {
            setError(getErrorMessage(err, "Could not delete the campaign."));
        }
    }

    return (
        <form onSubmit={save} className="space-y-4">
            <label className={labelClass}>
                Name
                <input value={name} maxLength={255} onChange={event => setName(event.target.value)} className={inputClass} />
            </label>
            <label className={labelClass}>
                Game system
                <input value={system} maxLength={100} onChange={event => setSystem(event.target.value)} className={inputClass} />
            </label>
            <label className={labelClass}>
                Description
                <textarea rows={6} value={description} onChange={event => setDescription(event.target.value)} className={inputClass} />
            </label>
            <label className="flex items-center gap-2 text-sm text-zinc-700 dark:text-zinc-300">
                <input type="checkbox" checked={initiativeEnabled} onChange={event => setInitiativeEnabled(event.target.checked)} />
                Use initiative and turns at the live table
            </label>

            {error && <p role="alert" className="text-sm text-red-600 dark:text-red-400">{error}</p>}

            <div className="flex flex-wrap gap-2">
                <button
                    type="submit"
                    disabled={saving || !changed || name.trim().length === 0}
                    className="rounded-md bg-indigo-600 px-4 py-2 text-white hover:bg-indigo-500 disabled:cursor-not-allowed disabled:opacity-50"
                >
                    {saving ? "Saving..." : "Save changes"}
                </button>
                {changed && (
                    <button type="button" onClick={() => show(campaign)} className="rounded-md border border-zinc-300 px-4 py-2 dark:border-zinc-700">
                        Discard
                    </button>
                )}
                {campaign.role === "OWNER" && (
                    <button type="button" onClick={remove} className="ml-auto rounded-md bg-red-600 px-4 py-2 text-white hover:bg-red-500">
                        Delete campaign
                    </button>
                )}
            </div>
        </form>
    );
}
