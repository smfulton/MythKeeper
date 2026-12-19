import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { ArrowRight } from "lucide-react";

import { getErrorMessage } from "../../../api/client";
import CharacterCard from "../../campaign/characters/components/CharacterCard";
import CharacterForm from "../../campaign/characters/components/CharacterForm";
import { deleteCharacter, releaseCharacter, updateCharacter } from "../../campaign/characters/services/characterApi";
import type {
    PlayerCharacterRequest,
    PlayerCharacterResponse
} from "../../campaign/characters/types/character";
import { getMyCharacters } from "../../users/services/userService";
import { campaignPath } from "../../campaign/utils/campaignPaths";

interface CampaignGroup {
    campaignId: string;
    campaignName: string;
    characters: PlayerCharacterResponse[];
}

/** Characters grouped by campaign, campaigns in alphabetical order. */
function groupByCampaign(characters: PlayerCharacterResponse[]): CampaignGroup[] {
    const groups = new Map<string, CampaignGroup>();
    for (const character of characters) {
        const group = groups.get(character.campaignId)
            ?? { campaignId: character.campaignId, campaignName: character.campaignName, characters: [] };
        group.characters.push(character);
        groups.set(character.campaignId, group);
    }
    return [...groups.values()].sort((a, b) => a.campaignName.localeCompare(b.campaignName));
}

/** Every character I play, across all my campaigns. New characters are made inside a campaign. */
export default function MyCharacters() {

    const [characters, setCharacters] = useState<PlayerCharacterResponse[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [editingId, setEditingId] = useState<string | null>(null);

    // Bumping this re-runs the fetch effect after an update / delete.
    const [reloadKey, setReloadKey] = useState(0);
    const load = () => setReloadKey(key => key + 1);

    useEffect(() => {
        let cancelled = false;

        getMyCharacters()
            .then(data => {
                if (!cancelled) {
                    setCharacters(data);
                    setError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load your characters."));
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
    }, [reloadKey]);

    async function handleUpdate(character: PlayerCharacterResponse, request: PlayerCharacterRequest) {
        await updateCharacter(character.campaignId, character.id, request);
        setEditingId(null);
        load();
    }

    async function handleDelete(character: PlayerCharacterResponse) {
        if (!window.confirm(`Delete ${character.name}? This cannot be undone.`)) {
            return;
        }

        try {
            await deleteCharacter(character.campaignId, character.id);
            load();
        } catch (err) {
            setError(getErrorMessage(err, "Could not delete the character."));
        }
    }

    async function handleRelease(character: PlayerCharacterResponse) {
        if (!window.confirm(`Release ${character.name}? Any changes are kept, and another player can claim it.`)) {
            return;
        }

        try {
            await releaseCharacter(character.campaignId, character.id);
            load();
        } catch (err) {
            setError(getErrorMessage(err, "Could not release the character."));
        }
    }

    const groups = groupByCampaign(characters);

    return (
        <div className="mx-auto w-full max-w-5xl space-y-6 p-6">

            <section>
                <h1 className="text-3xl font-bold text-zinc-900 dark:text-zinc-100">My Characters</h1>
                <p className="text-zinc-600 dark:text-zinc-400">
                    {characters.length === 1 ? "1 character" : `${characters.length} characters`}
                    {groups.length > 1 && ` in ${groups.length} campaigns`}.
                    {" "}To add one, open a campaign.
                </p>
            </section>

            {loading && <p className="text-sm text-zinc-500">Loading characters...</p>}

            {error && <p className="text-sm text-red-500">{error}</p>}

            {!loading && !error && characters.length === 0 && (
                <div className="rounded-xl border border-dashed border-zinc-300 p-6 text-center dark:border-zinc-700">
                    <p className="text-zinc-500">
                        You have no characters yet. Open a campaign to claim or create one.
                    </p>
                    <Link
                        to="/campaigns"
                        className="mt-3 inline-block text-sm font-medium text-indigo-600 hover:text-indigo-500 dark:text-indigo-400"
                    >
                        Go to campaigns
                    </Link>
                </div>
            )}

            {groups.map(group => (
                <section
                    key={group.campaignId}
                    className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950"
                >
                    <div className="mb-4 flex items-center justify-between gap-3">
                        <h2 className="truncate text-lg font-semibold text-zinc-900 dark:text-zinc-100">
                            {group.campaignName}
                        </h2>
                        <Link
                            to={campaignPath({ id: group.campaignId, name: group.campaignName })}
                            className="flex shrink-0 items-center gap-1 text-sm text-indigo-600 hover:text-indigo-500 dark:text-indigo-400"
                        >
                            Open campaign
                            <ArrowRight size={14} aria-hidden="true" />
                        </Link>
                    </div>

                    <div className="grid gap-3 md:grid-cols-2">
                        {group.characters.map(character =>
                            editingId === character.id ? (
                                <div key={character.id} className="md:col-span-2">
                                    <CharacterForm
                                        initial={character}
                                        onSubmit={request => handleUpdate(character, request)}
                                        onCancel={() => setEditingId(null)}
                                    />
                                </div>
                            ) : (
                                <CharacterCard
                                    key={character.id}
                                    character={character}
                                    showPlayer={false}
                                    onEdit={() => setEditingId(character.id)}
                                    onChanged={load}
                                    onDelete={() => handleDelete(character)}
                                    onRelease={() => handleRelease(character)}
                                />
                            )
                        )}
                    </div>
                </section>
            ))}
        </div>
    );
}
