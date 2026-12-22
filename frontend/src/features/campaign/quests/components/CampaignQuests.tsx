import { useEffect, useState } from "react";
import { Plus } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import EmptyState from "../../../../components/ui/EmptyState";
import { RECOVERABLE } from "../../trash/utils/trash";
import QuestCard from "./QuestCard";
import QuestForm from "./QuestForm";
import { createQuest, deleteQuest, getQuests, updateQuest } from "../services/questApi";
import { getNpcs } from "../../npcs/services/npcApi";
import { getLocations } from "../../locations/services/locationApi";
import type { NpcResponse } from "../../npcs/types/npc";
import type { LocationResponse } from "../../locations/types/location";
import type { SearchFocus } from "../../search/types/focus";
import { QUEST_STATUS_LABELS, type QuestRequest, type QuestResponse, type QuestStatus } from "../types/quest";

interface Props {
    campaignId: string;
    /** OWNER or DM: may add, edit and delete quests. */
    canManage: boolean;
    /** Bumped by the workspace when NPCs or locations change, so linked names stay current. */
    refreshKey: number;
    /** A quest picked in search: the panel reveals it once per jump. */
    focus?: SearchFocus | null;
}

type Filter = QuestStatus | "ALL";

const FILTERS: Filter[] = ["ACTIVE", "COMPLETED", "FAILED", "ALL"];

/** The quest log inside a campaign workspace: active quests first, with status tabs. */
export default function CampaignQuests({ campaignId, canManage, refreshKey, focus = null }: Props) {

    const [quests, setQuests] = useState<QuestResponse[]>([]);
    const [npcs, setNpcs] = useState<NpcResponse[]>([]);
    const [locations, setLocations] = useState<LocationResponse[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [creating, setCreating] = useState(false);
    const [editingId, setEditingId] = useState<string | null>(null);
    const [filter, setFilter] = useState<Filter>("ACTIVE");

    // Bumping this re-runs the fetch effect after a create / update / delete.
    const [reloadKey, setReloadKey] = useState(0);
    const load = () => setReloadKey(key => key + 1);

    useEffect(() => {
        let cancelled = false;

        // Only the OWNER/DM edits quests, so only they need the giver and location options.
        Promise.all([
            getQuests(campaignId),
            canManage ? getNpcs(campaignId) : Promise.resolve([]),
            canManage ? getLocations(campaignId) : Promise.resolve([])
        ])
            .then(([questData, npcData, locationData]) => {
                if (!cancelled) {
                    setQuests(questData);
                    setNpcs(npcData);
                    setLocations(locationData);
                    setError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load quests."));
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

    async function handleCreate(request: QuestRequest) {
        await createQuest(campaignId, request);
        setCreating(false);
        // Show the tab the new quest landed in.
        setFilter(request.status);
        load();
    }

    async function handleUpdate(questId: string, request: QuestRequest) {
        await updateQuest(campaignId, questId, request);
        setEditingId(null);
        load();
    }

    async function handleDelete(quest: QuestResponse) {
        if (!window.confirm(`Delete the quest "${quest.title}"? ${RECOVERABLE}`)) {
            return;
        }

        try {
            await deleteQuest(campaignId, quest.id);
            load();
        } catch (err) {
            setError(getErrorMessage(err, "Could not delete the quest."));
        }
    }

    // A quest picked in search: switch to "All" if the current tab hides it (once per jump).
    const [revealedKey, setRevealedKey] = useState<string | null>(null);
    if (focus && focus.key !== revealedKey && quests.length > 0) {
        setRevealedKey(focus.key);
        const target = quests.find(quest => quest.id === focus.id);
        if (target && filter !== "ALL" && target.status !== filter) {
            setFilter("ALL");
        }
    }

    const counts = {
        ACTIVE: quests.filter(quest => quest.status === "ACTIVE").length,
        COMPLETED: quests.filter(quest => quest.status === "COMPLETED").length,
        FAILED: quests.filter(quest => quest.status === "FAILED").length,
        ALL: quests.length
    };
    const shown = filter === "ALL" ? quests : quests.filter(quest => quest.status === filter);

    return (
        <div className="card">

            <div className="flex items-center justify-between">
                <div>
                    <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Quests</h2>
                    <p className="text-sm text-zinc-500">
                        {counts.ACTIVE} active · {quests.length} total
                    </p>
                </div>

                {canManage && !creating && (quests.length > 0 || loading || error) && (
                    <button
                        onClick={() => {
                            setCreating(true);
                            setEditingId(null);
                        }}
                        className="btn btn-primary"
                    >
                        <Plus size={16} />
                        Add Quest
                    </button>
                )}
            </div>

            {quests.length > 0 && (
                <div role="tablist" aria-label="Filter quests by status" className="mt-4 flex flex-wrap gap-1">
                    {FILTERS.map(value => (
                        <button
                            key={value}
                            role="tab"
                            aria-selected={filter === value}
                            onClick={() => setFilter(value)}
                            className={`rounded-md px-3 py-1 text-sm ${
                                filter === value
                                    ? "bg-zinc-900 text-white dark:bg-zinc-100 dark:text-zinc-900"
                                    : "text-zinc-600 hover:bg-zinc-100 dark:text-zinc-400 dark:hover:bg-zinc-900"
                            }`}
                        >
                            {value === "ALL" ? "All" : QUEST_STATUS_LABELS[value]}
                            <span className="ml-1 opacity-60">{counts[value]}</span>
                        </button>
                    ))}
                </div>
            )}

            <div className="mt-4 space-y-3">

                {creating && (
                    <QuestForm
                        npcs={npcs}
                        locations={locations}
                        onSubmit={handleCreate}
                        onCancel={() => setCreating(false)}
                    />
                )}

                {loading && <p className="text-sm text-zinc-500">Loading quests...</p>}

                {error && <p className="text-sm text-red-500">{error}</p>}

                {!loading && !error && quests.length === 0 && !creating && (
                    <EmptyState action={canManage && { label: "Add Quest", onClick: () => setCreating(true) }}>
                        {canManage
                            ? "No quests yet. Add the hooks and goals your party is chasing."
                            : "No quests have been shared yet."}
                    </EmptyState>
                )}

                {!loading && quests.length > 0 && shown.length === 0 && (
                    <p className="text-sm text-zinc-500">
                        No {QUEST_STATUS_LABELS[filter as QuestStatus].toLowerCase()} quests.
                    </p>
                )}

                <div className="grid grid-cols-1 gap-3 xl:grid-cols-2">
                    {shown.map(quest =>
                        editingId === quest.id ? (
                            <div key={quest.id} className="xl:col-span-2">
                                <QuestForm
                                    initial={quest}
                                    npcs={npcs}
                                    locations={locations}
                                    onSubmit={request => handleUpdate(quest.id, request)}
                                    onCancel={() => setEditingId(null)}
                                />
                            </div>
                        ) : (
                            <QuestCard
                                key={quest.id}
                                quest={quest}
                                onEdit={() => {
                                    setEditingId(quest.id);
                                    setCreating(false);
                                }}
                                onDelete={() => handleDelete(quest)}
                            />
                        )
                    )}
                </div>
            </div>
        </div>
    );
}
