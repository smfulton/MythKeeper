import { type FormEvent, useState } from "react";

import { getErrorMessage } from "../../../../api/client";
import { VISIBILITY_OPTIONS, type Visibility } from "../../types/visibility";
import LocationSelect from "../../locations/components/LocationSelect";
import type { LocationResponse } from "../../locations/types/location";
import type { NpcResponse } from "../../npcs/types/npc";
import {
    QUEST_STATUS_LABELS,
    type QuestRequest,
    type QuestResponse,
    type QuestStatus
} from "../types/quest";

interface Props {
    /** Pass a quest to edit it; omit to create a new one. */
    initial?: QuestResponse;
    /** NPCs to pick the quest giver from. */
    npcs: NpcResponse[];
    /** Locations to pick from. */
    locations: LocationResponse[];
    onSubmit: (request: QuestRequest) => Promise<void>;
    onCancel: () => void;
}

const inputClass = `
    mt-1 w-full rounded-lg border border-zinc-300 bg-white px-3 py-2 text-zinc-900
    dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100
`;

const labelText = "text-zinc-600 dark:text-zinc-400";

export default function QuestForm({ initial, npcs, locations, onSubmit, onCancel }: Props) {

    const [title, setTitle] = useState(initial?.title ?? "");
    const [status, setStatus] = useState<QuestStatus>(initial?.status ?? "ACTIVE");
    const [visibility, setVisibility] = useState<Visibility>(initial?.visibility ?? "PUBLIC");
    const [reward, setReward] = useState(initial?.reward ?? "");
    const [giverNpcId, setGiverNpcId] = useState<number | null>(initial?.giverNpcId ?? null);
    const [locationId, setLocationId] = useState<number | null>(initial?.locationId ?? null);
    const [description, setDescription] = useState(initial?.description ?? "");
    const [gmNotes, setGmNotes] = useState(initial?.gmNotes ?? "");
    const [submitting, setSubmitting] = useState(false);
    const [error, setError] = useState("");

    async function handleSubmit(event: FormEvent) {
        event.preventDefault();
        setError("");
        setSubmitting(true);

        try {
            await onSubmit({
                title: title.trim(),
                status,
                reward,
                giverNpcId,
                locationId,
                description,
                gmNotes,
                visibility
            });
        } catch (err) {
            setError(getErrorMessage(err, "Could not save the quest."));
            setSubmitting(false);
        }
    }

    return (
        <form
            onSubmit={handleSubmit}
            className="space-y-3 rounded-lg border border-zinc-200 bg-zinc-50 p-4 dark:border-zinc-800 dark:bg-zinc-900"
        >
            <label className="block text-sm">
                <span className={labelText}>Title</span>
                <input
                    value={title}
                    required
                    maxLength={150}
                    placeholder="Find Gundren Rockseeker"
                    onChange={e => setTitle(e.target.value)}
                    className={inputClass}
                />
            </label>

            <div className="grid gap-3 sm:grid-cols-2">
                <label className="block text-sm">
                    <span className={labelText}>Status</span>
                    <select
                        value={status}
                        onChange={e => setStatus(e.target.value as QuestStatus)}
                        className={inputClass}
                    >
                        {(Object.keys(QUEST_STATUS_LABELS) as QuestStatus[]).map(value => (
                            <option key={value} value={value}>{QUEST_STATUS_LABELS[value]}</option>
                        ))}
                    </select>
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

                <label className="block text-sm">
                    <span className={labelText}>Given by</span>
                    <select
                        value={giverNpcId ?? ""}
                        onChange={e => setGiverNpcId(e.target.value === "" ? null : Number(e.target.value))}
                        className={inputClass}
                    >
                        <option value="">{npcs.length > 0 ? "No one in particular" : "No NPCs yet"}</option>
                        {npcs.map(npc => (
                            <option key={npc.id} value={npc.id}>{npc.name}</option>
                        ))}
                    </select>
                </label>

                <label className="block text-sm">
                    <span className={labelText}>Where</span>
                    <LocationSelect
                        locations={locations}
                        value={locationId}
                        onChange={setLocationId}
                        emptyLabel={locations.length > 0 ? "Nowhere in particular" : "No locations yet"}
                        className={inputClass}
                    />
                </label>
            </div>

            <label className="block text-sm">
                <span className={labelText}>Reward</span>
                <input
                    value={reward}
                    maxLength={255}
                    placeholder="10 gp each from the Lionshield Coster"
                    onChange={e => setReward(e.target.value)}
                    className={inputClass}
                />
            </label>

            <label className="block text-sm">
                <span className={labelText}>Description (what the players know)</span>
                <textarea
                    rows={3}
                    value={description}
                    maxLength={20000}
                    onChange={e => setDescription(e.target.value)}
                    className={inputClass}
                />
            </label>

            <label className="block text-sm">
                <span className={labelText}>GM notes (never shown to players)</span>
                <textarea
                    rows={3}
                    value={gmNotes}
                    maxLength={20000}
                    placeholder="Twists, what really happens, how it ties in"
                    onChange={e => setGmNotes(e.target.value)}
                    className={inputClass}
                />
            </label>

            {error && <p className="text-sm text-red-500">{error}</p>}

            <div className="flex gap-2">
                <button
                    type="submit"
                    disabled={submitting || title.trim().length === 0}
                    className="rounded-md bg-indigo-600 px-4 py-2 text-sm text-white hover:bg-indigo-500 disabled:cursor-not-allowed disabled:opacity-50"
                >
                    {submitting ? "Saving..." : initial ? "Save Quest" : "Add Quest"}
                </button>

                <button
                    type="button"
                    onClick={onCancel}
                    className="rounded-md border border-zinc-300 px-4 py-2 text-sm text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
                >
                    Cancel
                </button>
            </div>
        </form>
    );
}
