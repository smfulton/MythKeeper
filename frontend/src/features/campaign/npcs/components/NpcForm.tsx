import { type FormEvent, useState } from "react";

import { getErrorMessage } from "../../../../api/client";
import CreatureSizeSelect from "../../components/CreatureSizeSelect";
import type { CreatureSize } from "../../types/creatureSize";
import { VISIBILITY_OPTIONS, type Visibility } from "../../types/visibility";
import LocationSelect from "../../locations/components/LocationSelect";
import type { LocationResponse } from "../../locations/types/location";
import {
    NPC_STATUS_LABELS,
    type NpcRequest,
    type NpcResponse,
    type NpcStatus
} from "../types/npc";

interface Props {
    /** Pass an NPC to edit it; omit to create a new one. */
    initial?: NpcResponse;
    /** Locations to pick from. */
    locations: LocationResponse[];
    onSubmit: (request: NpcRequest) => Promise<void>;
    onCancel: () => void;
}

const inputClass = `
    mt-1 w-full rounded-lg border border-zinc-300 bg-white px-3 py-2 text-zinc-900
    dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100
`;

const labelText = "text-zinc-600 dark:text-zinc-400";

export default function NpcForm({ initial, locations, onSubmit, onCancel }: Props) {

    const [name, setName] = useState(initial?.name ?? "");
    const [title, setTitle] = useState(initial?.title ?? "");
    const [status, setStatus] = useState<NpcStatus>(initial?.status ?? "ALIVE");
    const [creatureSize, setCreatureSize] = useState<CreatureSize>(initial?.creatureSize ?? "MEDIUM");
    const [visibility, setVisibility] = useState<Visibility>(initial?.visibility ?? "PUBLIC");
    const [locationId, setLocationId] = useState<string | null>(initial?.locationId ?? null);
    const [description, setDescription] = useState(initial?.description ?? "");
    const [gmNotes, setGmNotes] = useState(initial?.gmNotes ?? "");
    const [submitting, setSubmitting] = useState(false);
    const [error, setError] = useState("");

    async function handleSubmit(event: FormEvent) {
        event.preventDefault();
        setError("");
        setSubmitting(true);

        try {
            await onSubmit({ name: name.trim(), title, status, creatureSize, locationId, description, gmNotes, visibility });
        } catch (err) {
            setError(getErrorMessage(err, "Could not save the NPC."));
            setSubmitting(false);
        }
    }

    return (
        <form
            onSubmit={handleSubmit}
            className="space-y-3 rounded-lg border border-zinc-200 bg-zinc-50 p-4 dark:border-zinc-800 dark:bg-zinc-900"
        >
            <div className="grid gap-3 sm:grid-cols-2">
                <label className="block text-sm">
                    <span className={labelText}>Name</span>
                    <input
                        value={name}
                        required
                        maxLength={100}
                        placeholder="Sildar Hallwinter"
                        onChange={e => setName(e.target.value)}
                        className={inputClass}
                    />
                </label>

                <label className="block text-sm">
                    <span className={labelText}>Title / role</span>
                    <input
                        value={title}
                        maxLength={150}
                        placeholder="Knight of the Lords' Alliance"
                        onChange={e => setTitle(e.target.value)}
                        className={inputClass}
                    />
                </label>

                <label className="block text-sm">
                    <span className={labelText}>Status</span>
                    <select
                        value={status}
                        onChange={e => setStatus(e.target.value as NpcStatus)}
                        className={inputClass}
                    >
                        {(Object.keys(NPC_STATUS_LABELS) as NpcStatus[]).map(value => (
                            <option key={value} value={value}>{NPC_STATUS_LABELS[value]}</option>
                        ))}
                    </select>
                </label>

                <label className="block text-sm">
                    <span className={labelText}>Size (new tokens start with it)</span>
                    <CreatureSizeSelect value={creatureSize} onChange={setCreatureSize} className={inputClass} />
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
                <span className={labelText}>Usually found at</span>
                <LocationSelect
                    locations={locations}
                    value={locationId}
                    onChange={setLocationId}
                    emptyLabel={locations.length > 0 ? "Unknown / nowhere fixed" : "No locations yet"}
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
                    placeholder="Motives, secrets, what they know"
                    onChange={e => setGmNotes(e.target.value)}
                    className={inputClass}
                />
            </label>

            {error && <p className="text-sm text-red-500">{error}</p>}

            <div className="flex gap-2">
                <button
                    type="submit"
                    disabled={submitting || name.trim().length === 0}
                    className="rounded-md bg-indigo-600 px-4 py-2 text-sm text-white hover:bg-indigo-500 disabled:cursor-not-allowed disabled:opacity-50"
                >
                    {submitting ? "Saving..." : initial ? "Save NPC" : "Add NPC"}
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
