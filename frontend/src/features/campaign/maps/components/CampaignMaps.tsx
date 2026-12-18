import { useEffect, useState } from "react";
import { Check, MapPin, Pencil, Plus, Trash2, X } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import LocationSelect from "../../locations/components/LocationSelect";
import { getLocations } from "../../locations/services/locationApi";
import type { LocationResponse } from "../../locations/types/location";
import { deleteMap, getMaps, updateMap } from "../services/mapApi";
import { formatBytes, type CampaignMapResponse } from "../types/map";
import MapThumbnail from "./MapThumbnail";
import MapUploadForm from "./MapUploadForm";

interface Props {
    campaignId: string;
    /** Bumped by the workspace when locations change, so names and the picker stay current. */
    refreshKey: number;
}

const inputClass = `
    w-full rounded-md border border-zinc-300 bg-white px-2 py-1 text-sm text-zinc-900
    dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100
`;

/**
 * The GM's map library (OWNER/DM only; the workspace doesn't show it to players). Players
 * see a map once the GM shows it in a live session.
 */
export default function CampaignMaps({ campaignId, refreshKey }: Props) {
    const [maps, setMaps] = useState<CampaignMapResponse[]>([]);
    const [locations, setLocations] = useState<LocationResponse[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [uploading, setUploading] = useState(false);
    const [editing, setEditing] = useState<{ id: string; name: string; locationId: string | null } | null>(null);
    const [viewing, setViewing] = useState<{ url: string; name: string } | null>(null);
    const [reloadKey, setReloadKey] = useState(0);

    useEffect(() => {
        let cancelled = false;

        Promise.all([getMaps(campaignId), getLocations(campaignId)])
            .then(([mapData, locationData]) => {
                if (!cancelled) {
                    setMaps(mapData);
                    setLocations(locationData);
                    setError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load maps."));
                }
            })
            .finally(() => {
                if (!cancelled) {
                    setLoading(false);
                }
            });

        return () => {
            cancelled = true;
        };
    }, [campaignId, reloadKey, refreshKey]);

    useEffect(() => {
        if (!viewing) {
            return;
        }
        const close = (event: KeyboardEvent) => {
            if (event.key === "Escape") {
                setViewing(null);
            }
        };
        window.addEventListener("keydown", close);
        return () => window.removeEventListener("keydown", close);
    }, [viewing]);

    async function saveEdit() {
        if (!editing || !editing.name.trim()) {
            return;
        }
        try {
            await updateMap(campaignId, editing.id, { name: editing.name.trim(), locationId: editing.locationId });
            setEditing(null);
            setReloadKey(key => key + 1);
        } catch (err) {
            setError(getErrorMessage(err, "Could not save the map."));
        }
    }

    async function remove(map: CampaignMapResponse) {
        if (!window.confirm(`Delete the map "${map.name}"? Its image is deleted too.`)) {
            return;
        }
        try {
            await deleteMap(campaignId, map.id);
            setReloadKey(key => key + 1);
        } catch (err) {
            setError(getErrorMessage(err, "Could not delete the map."));
        }
    }

    return (
        <div className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950">

            <div className="flex items-center justify-between">
                <div>
                    <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Maps</h2>
                    <p className="text-sm text-zinc-500">
                        {maps.length} map{maps.length !== 1 && "s"} · only GMs see this list
                    </p>
                </div>

                {!uploading && (
                    <button
                        onClick={() => setUploading(true)}
                        className="flex items-center gap-1 rounded-md bg-indigo-600 px-3 py-2 text-sm text-white hover:bg-indigo-500"
                    >
                        <Plus size={16} />
                        Upload Map
                    </button>
                )}
            </div>

            <div className="mt-4 space-y-3">

                {uploading && (
                    <MapUploadForm
                        campaignId={campaignId}
                        locations={locations}
                        onUploaded={() => {
                            setUploading(false);
                            setReloadKey(key => key + 1);
                        }}
                        onCancel={() => setUploading(false)}
                    />
                )}

                {loading && <p className="text-sm text-zinc-500">Loading maps...</p>}

                {error && <p className="text-sm text-red-500">{error}</p>}

                {!loading && !error && maps.length === 0 && !uploading && (
                    <p className="text-sm text-zinc-500">
                        No maps yet. Upload a battle map or region map to show it at the table later.
                    </p>
                )}

                {maps.length > 0 && (
                    <ul className="grid gap-3 sm:grid-cols-2">
                        {maps.map(map => {
                            const isEditing = editing?.id === map.id;
                            return (
                                <li
                                    key={map.id}
                                    className="overflow-hidden rounded-lg border border-zinc-200 dark:border-zinc-800"
                                >
                                    <MapThumbnail
                                        campaignId={campaignId}
                                        mapId={map.id}
                                        name={map.name}
                                        className="h-32 w-full rounded-none"
                                        onClick={url => setViewing({ url, name: map.name })}
                                    />

                                    <div className="space-y-1 p-3">
                                        {isEditing ? (
                                            <div className="space-y-2">
                                                <input
                                                    value={editing.name}
                                                    onChange={e => setEditing({ ...editing, name: e.target.value })}
                                                    onKeyDown={e => {
                                                        if (e.key === "Enter") void saveEdit();
                                                        if (e.key === "Escape") setEditing(null);
                                                    }}
                                                    maxLength={100}
                                                    aria-label="Map name"
                                                    className={inputClass}
                                                    autoFocus
                                                />
                                                <LocationSelect
                                                    locations={locations}
                                                    value={editing.locationId}
                                                    onChange={locationId => setEditing({ ...editing, locationId })}
                                                    emptyLabel="No location"
                                                    className={inputClass}
                                                />
                                                <div className="flex justify-end gap-1">
                                                    <button
                                                        onClick={() => setEditing(null)}
                                                        className="rounded p-1 text-zinc-500 hover:bg-zinc-100 dark:hover:bg-zinc-800"
                                                        aria-label="Cancel"
                                                    >
                                                        <X size={16} />
                                                    </button>
                                                    <button
                                                        onClick={() => void saveEdit()}
                                                        disabled={!editing.name.trim()}
                                                        className="rounded p-1 text-indigo-600 hover:bg-indigo-50 disabled:opacity-40 dark:hover:bg-indigo-950"
                                                        aria-label="Save"
                                                    >
                                                        <Check size={16} />
                                                    </button>
                                                </div>
                                            </div>
                                        ) : (
                                            <>
                                                <div className="flex items-start justify-between gap-2">
                                                    <p className="truncate font-medium text-zinc-900 dark:text-zinc-100" title={map.name}>
                                                        {map.name}
                                                    </p>
                                                    <div className="flex shrink-0 gap-1">
                                                        <button
                                                            onClick={() => setEditing({ id: map.id, name: map.name, locationId: map.locationId })}
                                                            className="rounded p-1 text-zinc-500 hover:bg-zinc-100 hover:text-zinc-800 dark:hover:bg-zinc-800 dark:hover:text-zinc-200"
                                                            aria-label={`Edit ${map.name}`}
                                                        >
                                                            <Pencil size={14} />
                                                        </button>
                                                        <button
                                                            onClick={() => void remove(map)}
                                                            className="rounded p-1 text-zinc-500 hover:bg-red-50 hover:text-red-600 dark:hover:bg-red-950"
                                                            aria-label={`Delete ${map.name}`}
                                                        >
                                                            <Trash2 size={14} />
                                                        </button>
                                                    </div>
                                                </div>
                                                <p className="text-xs text-zinc-500">
                                                    {map.width} × {map.height} · {formatBytes(map.sizeBytes)}
                                                </p>
                                                {map.locationName && (
                                                    <p className="flex items-center gap-1 text-xs text-zinc-500">
                                                        <MapPin size={12} />
                                                        {map.locationName}
                                                    </p>
                                                )}
                                            </>
                                        )}
                                    </div>
                                </li>
                            );
                        })}
                    </ul>
                )}
            </div>

            {viewing && (
                <div
                    role="dialog"
                    aria-modal="true"
                    aria-label={viewing.name}
                    onClick={() => setViewing(null)}
                    className="fixed inset-0 z-50 flex flex-col items-center justify-center gap-3 bg-black/80 p-6"
                >
                    <img
                        src={viewing.url}
                        alt={viewing.name}
                        className="max-h-[85vh] max-w-full rounded object-contain shadow-2xl"
                    />
                    <p className="text-sm text-zinc-200">{viewing.name} · click or press Esc to close</p>
                </div>
            )}
        </div>
    );
}
