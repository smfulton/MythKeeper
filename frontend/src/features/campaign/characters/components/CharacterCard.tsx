import type { ReactNode } from "react";
import { Link } from "react-router-dom";
import { FileText, Pencil, Trash2, Undo2 } from "lucide-react";

import ExpandableText from "../../components/ExpandableText";
import { sizeLabel } from "../../types/creatureSize";
import { sheetPath } from "../../utils/campaignPaths";
import { characterPicture, setCharacterPicture } from "../../pictures/pictureApi";
import PicturePicker from "../../pictures/PicturePicker";
import type { PlayerCharacterResponse } from "../types/character";

interface Props {
    character: PlayerCharacterResponse;
    onEdit: () => void;
    /** Its picture changed. */
    onChanged: () => void;
    onDelete: () => void;
    onRelease?: () => void;
    onClaim?: () => void;
    busy?: boolean;
    /** Show who plays it; off on My Characters, where it's always you. */
    showPlayer?: boolean;
    /** Extra controls at the bottom (the GM's). */
    children?: ReactNode;
}

const iconButton = "rounded p-1.5 text-zinc-500 hover:bg-zinc-200 hover:text-zinc-900 disabled:opacity-50 dark:hover:bg-zinc-800 dark:hover:text-zinc-100";

function claimLine(character: PlayerCharacterResponse): string {
    if (character.claimStatus === "CLAIMED") {
        return `Played by ${character.ownerDisplayName}`;
    }
    if (character.claimStatus === "PENDING") {
        return `Waiting for the GM to approve ${character.requestedByDisplayName}`;
    }
    return character.reservedForDisplayName ? `Reserved for ${character.reservedForDisplayName}` : "Unclaimed";
}

export default function CharacterCard({
    character, onEdit, onChanged, onDelete, onRelease, onClaim, busy = false, showPlayer = true, children
}: Props) {

    const subtitle = [character.summary, character.creatureSize !== "MEDIUM" && sizeLabel(character.creatureSize)]
        .filter(Boolean)
        .join(" · ");
    const releaseLabel = character.claimStatus === "PENDING" ? "Withdraw claim on" : "Release";

    return (
        <div id={`character-${character.id}`} className="rounded-lg bg-zinc-100 p-4 dark:bg-zinc-900">
            <div className="flex items-start justify-between gap-3">
                <PicturePicker
                    picture={characterPicture(character)}
                    name={character.name}
                    editable={character.editable}
                    onChange={image => setCharacterPicture(character.campaignId, character.id, image).then(onChanged)}
                />
                <div className="min-w-0 flex-1">
                    <h3 className="truncate font-medium text-zinc-900 dark:text-zinc-100">
                        {character.name}
                    </h3>
                    <p className="text-sm text-zinc-500">
                        {subtitle}
                    </p>
                </div>

                <div className="flex shrink-0 gap-1">
                    {character.editable && (
                        <button onClick={onEdit} disabled={busy} aria-label={`Edit ${character.name}`} title="Edit" className={iconButton}>
                            <Pencil size={16} />
                        </button>
                    )}
                    {character.canRelease && onRelease && (
                        <button
                            onClick={onRelease}
                            disabled={busy}
                            aria-label={`${releaseLabel} ${character.name}`}
                            title={character.claimStatus === "PENDING" ? "Withdraw claim" : "Release (someone else can claim it)"}
                            className={iconButton}
                        >
                            <Undo2 size={16} />
                        </button>
                    )}
                    {character.canDelete && (
                        <button
                            onClick={onDelete}
                            disabled={busy}
                            aria-label={`Delete ${character.name}`}
                            title="Delete"
                            className="rounded p-1.5 text-zinc-500 hover:bg-red-500/10 hover:text-red-500 disabled:opacity-50"
                        >
                            <Trash2 size={16} />
                        </button>
                    )}
                    {character.claimable && onClaim && (
                        <button
                            onClick={onClaim}
                            disabled={busy}
                            aria-label={`Claim ${character.name}`}
                            className="rounded-md bg-indigo-600 px-3 py-1.5 text-sm text-white hover:bg-indigo-500 disabled:opacity-50"
                        >
                            Claim
                        </button>
                    )}
                </div>
            </div>

            {character.description && (
                <div className="mt-2">
                    {/* An imported backstory can run to pages: the sheet has it all. */}
                    <ExpandableText text={character.description} previewLength={300} />
                </div>
            )}

            <Link
                to={sheetPath({ id: character.campaignId, name: character.campaignName }, character.id)}
                aria-label={`Sheet of ${character.name}`}
                className="mt-2 inline-flex items-center gap-1 text-sm text-indigo-600 hover:text-indigo-500 dark:text-indigo-400"
            >
                <FileText size={14} aria-hidden="true" />
                Character sheet
            </Link>

            {showPlayer && (
                <p className="mt-2 text-xs text-zinc-500">{claimLine(character)}</p>
            )}

            {children}
        </div>
    );
}
