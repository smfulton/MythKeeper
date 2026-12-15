import { type FormEvent, useMemo, useState } from "react";

import { getErrorMessage } from "../../../../api/client";
import { VISIBILITY_OPTIONS, type Visibility } from "../../types/visibility";
import LocationSelect from "./LocationSelect";
import {
    LOCATION_TYPE_LABELS,
    selfAndDescendantIds,
    type LocationRequest,
    type LocationResponse,
    type LocationType
} from "../types/location";

interface Props {
    /** Every location, for the parent picker. */
    locations: LocationResponse[];
    /** Pass a location to edit it; omit to create a new one. */
    initial?: LocationResponse;
    /** Preselected parent when creating ("Add sub-location"). */
    initialParentId?: number | null;
    onSubmit: (request: LocationRequest) => Promise<void>;
    onCancel: () => void;
}

const inputClass = `
    mt-1 w-full rounded-lg border border-zinc-300 bg-white px-3 py-2 text-zinc-900
    dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100
`;

const labelText = "text-zinc-600 dark:text-zinc-400";

export default function LocationForm({ locations, initial, initialParentId = null, onSubmit, onCancel }: Props) {

    const [name, setName] = useState(initial?.name ?? "");
    const [type, setType] = useState<LocationType>(initial?.type ?? "SETTLEMENT");
    const [parentId, setParentId] = useState<number | null>(initial ? initial.parentId : initialParentId);
    const [visibility, setVisibility] = useState<Visibility>(initial?.visibility ?? "PUBLIC");
    const [description, setDescription] = useState(initial?.description ?? "");
    const [gmNotes, setGmNotes] = useState(initial?.gmNotes ?? "");
    const [submitting, setSubmitting] = useState(false);
    const [error, setError] = useState("");

    // A location can't move inside itself or its own sub-locations.
    const exclude = useMemo(
        () => (initial ? selfAndDescendantIds(locations, initial.id) : undefined),
        [locations, initial]
    );

    async function handleSubmit(event: FormEvent) {
        event.preventDefault();
        setError("");
        setSubmitting(true);

        try {
            await onSubmit({ name: name.trim(), parentId, type, description, gmNotes, visibility });
        } catch (err) {
            setError(getErrorMessage(err, "Could not save the location."));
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
                        placeholder="Phandalin"
                        onChange={e => setName(e.target.value)}
                        className={inputClass}
                    />
                </label>

                <label className="block text-sm">
                    <span className={labelText}>Type</span>
                    <select
                        value={type}
                        onChange={e => setType(e.target.value as LocationType)}
                        className={inputClass}
                    >
                        {(Object.keys(LOCATION_TYPE_LABELS) as LocationType[]).map(value => (
                            <option key={value} value={value}>{LOCATION_TYPE_LABELS[value]}</option>
                        ))}
                    </select>
                </label>

                <label className="block text-sm">
                    <span className={labelText}>Inside</span>
                    <LocationSelect
                        locations={locations}
                        value={parentId}
                        onChange={setParentId}
                        emptyLabel="Nothing (top level)"
                        exclude={exclude}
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
                    placeholder="Hidden rooms, traps, what's really going on"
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
                    {submitting ? "Saving..." : initial ? "Save Location" : "Add Location"}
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
