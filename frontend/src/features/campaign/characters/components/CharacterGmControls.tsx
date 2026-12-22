import type { CampaignMemberResponse } from "../../types/campaign";
import type { PlayerCharacterResponse } from "../types/character";

interface Props {
    character: PlayerCharacterResponse;
    members: CampaignMemberResponse[];
    busy: boolean;
    onAssign: (username: string | null) => void;
    onReserve: (username: string | null) => void;
    onAnswer: (approve: boolean) => void;
}

const selectClass = "field field-sm mt-1 w-full";

/** GM: who plays a character, who it is kept for, and the answer to a pending claim. */
export default function CharacterGmControls({ character, members, busy, onAssign, onReserve, onAnswer }: Props) {

    const players = members.filter(member => member.role === "PLAYER");

    return (
        <div className="mt-3 space-y-3 border-t border-zinc-200 pt-3 dark:border-zinc-800">

            {character.claimStatus === "PENDING" && (
                <div className="flex flex-wrap items-center gap-2">
                    <p className="mr-auto text-sm text-zinc-700 dark:text-zinc-300">
                        {character.requestedByDisplayName} wants to play {character.name}.
                    </p>
                    <button
                        onClick={() => onAnswer(true)}
                        disabled={busy}
                        className="btn btn-sm btn-primary"
                    >
                        Approve
                    </button>
                    <button
                        onClick={() => onAnswer(false)}
                        disabled={busy}
                        className="btn btn-sm btn-secondary"
                    >
                        Decline
                    </button>
                </div>
            )}

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <label className="block text-xs text-zinc-500">
                    Played by
                    <select
                        value={character.ownerUsername ?? ""}
                        disabled={busy}
                        onChange={event => onAssign(event.target.value || null)}
                        className={selectClass}
                    >
                        <option value="">Nobody (unclaimed)</option>
                        {members.map(member => (
                            <option key={member.username} value={member.username}>{member.displayName}</option>
                        ))}
                    </select>
                </label>

                {character.ownerUsername === null && (
                    <label className="block text-xs text-zinc-500">
                        Who can claim it
                        <select
                            value={character.reservedForUsername ?? ""}
                            disabled={busy}
                            onChange={event => onReserve(event.target.value || null)}
                            className={selectClass}
                        >
                            <option value="">Any player</option>
                            {members
                                .filter(member => players.includes(member) || member.username === character.reservedForUsername)
                                .map(member => (
                                    <option key={member.username} value={member.username}>Only {member.displayName}</option>
                                ))}
                        </select>
                    </label>
                )}
            </div>
        </div>
    );
}
