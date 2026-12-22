import { useEffect, useState } from "react";
import { Plus, Search } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import EmptyState from "../../../../components/ui/EmptyState";
import { RECOVERABLE } from "../../trash/utils/trash";
import NpcCard from "./NpcCard";
import type { SearchFocus } from "../../search/types/focus";
import NpcForm from "./NpcForm";
import { createNpc, deleteNpc, getNpcs, updateNpc } from "../services/npcApi";
import { getLocations } from "../../locations/services/locationApi";
import type { LocationResponse } from "../../locations/types/location";
import type { NpcRequest, NpcResponse } from "../types/npc";

interface Props {
    campaignId: string;
    /** OWNER or DM: may add, edit and delete NPCs. */
    canManage: boolean;
    /** Bumped by the workspace when locations change, so location names stay current. */
    refreshKey: number;
    /** Tells the workspace NPCs changed ("NPCs here" on locations may be stale). */
    onChanged: () => void;
    /** An NPC picked in search: the panel reveals it once per jump. */
    focus?: SearchFocus | null;
}

/** Show the search box once the list is long enough to need it. */
const SEARCH_THRESHOLD = 5;

/** The NPC list inside a campaign workspace, alphabetical. */
export default function CampaignNpcs({ campaignId, canManage, refreshKey, onChanged, focus = null }: Props) {

    const [npcs, setNpcs] = useState<NpcResponse[]>([]);
    const [locations, setLocations] = useState<LocationResponse[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [creating, setCreating] = useState(false);
    const [editingId, setEditingId] = useState<string | null>(null);
    const [query, setQuery] = useState("");

    // Bumping this re-runs the fetch effect after a create / update / delete.
    const [reloadKey, setReloadKey] = useState(0);
    const load = () => {
        setReloadKey(key => key + 1);
        onChanged();
    };

    useEffect(() => {
        let cancelled = false;

        // Only the OWNER/DM edits NPCs, so only they need the location picker's options.
        Promise.all([getNpcs(campaignId), canManage ? getLocations(campaignId) : Promise.resolve([])])
            .then(([npcData, locationData]) => {
                if (!cancelled) {
                    setNpcs(npcData);
                    setLocations(locationData);
                    setError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load NPCs."));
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
    }, [campaignId, canManage, reloadKey, refreshKey]);

    async function handleCreate(request: NpcRequest) {
        await createNpc(campaignId, request);
        setCreating(false);
        load();
    }

    async function handleUpdate(npcId: string, request: NpcRequest) {
        await updateNpc(campaignId, npcId, request);
        setEditingId(null);
        load();
    }

    async function handleDelete(npc: NpcResponse) {
        if (!window.confirm(`Delete ${npc.name}? ${RECOVERABLE}`)) {
            return;
        }

        try {
            await deleteNpc(campaignId, npc.id);
            load();
        } catch (err) {
            setError(getErrorMessage(err, "Could not delete the NPC."));
        }
    }

    // An NPC picked in search: clear the name filter if it hides them (once per jump).
    const [revealedKey, setRevealedKey] = useState<string | null>(null);
    if (focus && focus.key !== revealedKey && npcs.length > 0) {
        setRevealedKey(focus.key);
        setQuery("");
    }

    const needle = query.trim().toLowerCase();
    const shown = needle
        ? npcs.filter(npc =>
            npc.name.toLowerCase().includes(needle) || (npc.title ?? "").toLowerCase().includes(needle))
        : npcs;

    return (
        <div className="card">

            <div className="flex items-center justify-between">
                <div>
                    <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">NPCs</h2>
                    <p className="text-sm text-zinc-500">
                        {npcs.length} NPC{npcs.length !== 1 && "s"}
                    </p>
                </div>

                {canManage && !creating && (npcs.length > 0 || loading || error) && (
                    <button
                        onClick={() => {
                            setCreating(true);
                            setEditingId(null);
                        }}
                        className="btn btn-primary"
                    >
                        <Plus size={16} />
                        Add NPC
                    </button>
                )}
            </div>

            <div className="mt-4 space-y-3">

                {creating && (
                    <NpcForm locations={locations} onSubmit={handleCreate} onCancel={() => setCreating(false)} />
                )}

                {npcs.length >= SEARCH_THRESHOLD && (
                    <label className="flex items-center gap-2 rounded-lg border border-zinc-300 px-3 py-2 dark:border-zinc-700">
                        <Search size={16} className="text-zinc-400" />
                        <input
                            value={query}
                            onChange={e => setQuery(e.target.value)}
                            placeholder="Search by name or title"
                            aria-label="Search NPCs"
                            className="w-full bg-transparent text-sm text-zinc-900 outline-none dark:text-zinc-100"
                        />
                    </label>
                )}

                {loading && <p className="text-sm text-zinc-500">Loading NPCs...</p>}

                {error && <p className="text-sm text-red-500">{error}</p>}

                {!loading && !error && npcs.length === 0 && !creating && (
                    <EmptyState action={canManage && { label: "Add NPC", onClick: () => setCreating(true) }}>
                        {canManage
                            ? "No NPCs yet. Add the allies, villains and shopkeepers your party meets."
                            : "No NPCs have been shared yet."}
                    </EmptyState>
                )}

                {needle && shown.length === 0 && (
                    <p className="text-sm text-zinc-500">No NPCs match "{query.trim()}".</p>
                )}

                <div className="grid grid-cols-1 gap-3 xl:grid-cols-2">
                    {shown.map(npc =>
                        editingId === npc.id ? (
                            <div key={npc.id} className="xl:col-span-2">
                                <NpcForm
                                    initial={npc}
                                    locations={locations}
                                    onSubmit={request => handleUpdate(npc.id, request)}
                                    onCancel={() => setEditingId(null)}
                                />
                            </div>
                        ) : (
                            <NpcCard
                                key={npc.id}
                                npc={npc}
                                onEdit={() => {
                                    setEditingId(npc.id);
                                    setCreating(false);
                                }}
                                onChanged={load}
                                onDelete={() => handleDelete(npc)}
                            />
                        )
                    )}
                </div>
            </div>
        </div>
    );
}
