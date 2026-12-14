import { useEffect, useState } from "react";
import { Plus } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import CharacterCard from "./CharacterCard";
import CharacterForm from "./CharacterForm";
import {
    createCharacter,
    deleteCharacter,
    getCharacters,
    updateCharacter
} from "../services/characterApi";
import type {
    PlayerCharacterRequest,
    PlayerCharacterResponse
} from "../types/character";

interface Props {
    campaignId: number;
}

/** The Characters panel inside a campaign workspace: list, create, edit, delete. */
export default function CampaignCharacters({ campaignId }: Props) {

    const [characters, setCharacters] = useState<PlayerCharacterResponse[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [creating, setCreating] = useState(false);
    const [editingId, setEditingId] = useState<number | null>(null);

    // Bumping this re-runs the fetch effect after a create / update / delete.
    const [reloadKey, setReloadKey] = useState(0);
    const load = () => setReloadKey(key => key + 1);

    useEffect(() => {
        let cancelled = false;

        getCharacters(campaignId)
            .then(data => {
                if (!cancelled) {
                    setCharacters(data);
                    setError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load characters."));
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
    }, [campaignId, reloadKey]);

    async function handleCreate(request: PlayerCharacterRequest) {
        await createCharacter(campaignId, request);
        setCreating(false);
        load();
    }

    async function handleUpdate(characterId: number, request: PlayerCharacterRequest) {
        await updateCharacter(campaignId, characterId, request);
        setEditingId(null);
        load();
    }

    async function handleDelete(character: PlayerCharacterResponse) {
        if (!window.confirm(`Delete ${character.name}? This cannot be undone.`)) {
            return;
        }

        try {
            await deleteCharacter(campaignId, character.id);
            load();
        } catch (err) {
            setError(getErrorMessage(err, "Could not delete the character."));
        }
    }

    return (
        <div className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950">

            <div className="flex items-center justify-between">
                <div>
                    <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">
                        Characters
                    </h2>
                    <p className="text-sm text-zinc-500">
                        {characters.length} character{characters.length !== 1 && "s"}
                    </p>
                </div>

                {!creating && (
                    <button
                        onClick={() => {
                            setCreating(true);
                            setEditingId(null);
                        }}
                        className="flex items-center gap-1 rounded-md bg-indigo-600 px-3 py-2 text-sm text-white hover:bg-indigo-500"
                    >
                        <Plus size={16} />
                        Add Character
                    </button>
                )}
            </div>

            <div className="mt-4 space-y-3">

                {creating && (
                    <CharacterForm
                        onSubmit={handleCreate}
                        onCancel={() => setCreating(false)}
                    />
                )}

                {loading && <p className="text-sm text-zinc-500">Loading characters...</p>}

                {error && <p className="text-sm text-red-500">{error}</p>}

                {!loading && !error && characters.length === 0 && !creating && (
                    <p className="text-sm text-zinc-500">
                        No characters yet. Add the first adventurer to this campaign.
                    </p>
                )}

                <div className="grid gap-3 xl:grid-cols-2">
                    {characters.map(character =>
                        editingId === character.id ? (
                            <div key={character.id} className="xl:col-span-2">
                                <CharacterForm
                                    initial={character}
                                    onSubmit={request => handleUpdate(character.id, request)}
                                    onCancel={() => setEditingId(null)}
                                />
                            </div>
                        ) : (
                            <CharacterCard
                                key={character.id}
                                character={character}
                                onEdit={() => {
                                    setEditingId(character.id);
                                    setCreating(false);
                                }}
                                onDelete={() => handleDelete(character)}
                            />
                        )
                    )}
                </div>
            </div>
        </div>
    );
}
