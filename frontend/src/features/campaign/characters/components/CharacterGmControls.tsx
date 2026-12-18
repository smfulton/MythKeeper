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

const selectClass = `
    mt-1 w-full rounded-md border border-zinc-300 bg-white px-2 py-1.5 text-sm text-zinc-900 disabled:opacity-50
    dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100
`;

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
                        className="rounded-md bg-indigo-600 px-3 py-1.5 text-sm text-white hover:bg-indigo-500 disabled:opacity-50"
                    >
                        Approve
                    </button>
                    <button
                        onClick={() => onAnswer(false)}
                        disabled={busy}
                        className="rounded-md border border-zinc-300 px-3 py-1.5 text-sm text-zinc-700 hover:bg-zinc-200 disabled:opacity-50 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
                    >
                        Decline
                    </button>
                </div>
            )}

            <div className="grid gap-3 sm:grid-cols-2">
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
