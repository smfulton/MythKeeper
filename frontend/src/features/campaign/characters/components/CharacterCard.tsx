import { Pencil, Trash2 } from "lucide-react";

import type { PlayerCharacterResponse } from "../types/character";

interface Props {
    character: PlayerCharacterResponse;
    onEdit: () => void;
    onDelete: () => void;
    /** Show the "Played by" line; off on My Characters, where it's always you. */
    showPlayer?: boolean;
}

export default function CharacterCard({ character, onEdit, onDelete, showPlayer = true }: Props) {

    const subtitle = [character.race, character.className]
        .filter(Boolean)
        .join(" ");

    return (
        <div id={`character-${character.id}`} className="rounded-lg bg-zinc-100 p-4 dark:bg-zinc-900">
            <div className="flex items-start justify-between gap-3">
                <div className="min-w-0">
                    <h3 className="truncate font-medium text-zinc-900 dark:text-zinc-100">
                        {character.name}
                    </h3>
                    <p className="text-sm text-zinc-500">
                        Level {character.level}
                        {subtitle && ` · ${subtitle}`}
                    </p>
                </div>

                {character.editable && (
                    <div className="flex shrink-0 gap-1">
                        <button
                            onClick={onEdit}
                            aria-label={`Edit ${character.name}`}
                            className="rounded p-1.5 text-zinc-500 hover:bg-zinc-200 hover:text-zinc-900 dark:hover:bg-zinc-800 dark:hover:text-zinc-100"
                        >
                            <Pencil size={16} />
                        </button>
                        <button
                            onClick={onDelete}
                            aria-label={`Delete ${character.name}`}
                            className="rounded p-1.5 text-zinc-500 hover:bg-red-500/10 hover:text-red-500"
                        >
                            <Trash2 size={16} />
                        </button>
                    </div>
                )}
            </div>

            {character.description && (
                <p className="mt-2 whitespace-pre-line text-sm text-zinc-600 dark:text-zinc-400">
                    {character.description}
                </p>
            )}

            {showPlayer && (
                <p className="mt-2 text-xs text-zinc-400">
                    Played by {character.ownerDisplayName || character.ownerUsername}
                </p>
            )}
        </div>
    );
}
