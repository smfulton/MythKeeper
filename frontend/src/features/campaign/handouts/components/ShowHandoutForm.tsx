import { useEffect, useState } from "react";

import { getErrorMessage } from "../../../../api/client";
import { getCampaignMembers } from "../../services/campaignService";
import type { CampaignMemberResponse } from "../../types/campaign";
import { showHandout } from "../services/handoutApi";
import type { HandoutResponse } from "../types/handout";
import { isShown } from "../utils/handouts";

interface Props {
    campaignId: string;
    handout: HandoutResponse;
    onSaved: (handout: HandoutResponse) => void;
    onCancel: () => void;
}

/** Who has a handout: everyone, chosen players or nobody. */
export default function ShowHandoutForm({ campaignId, handout, onSaved, onCancel }: Props) {
    const [players, setPlayers] = useState<CampaignMemberResponse[] | null>(null);
    const [everyone, setEveryone] = useState(handout.everyone || !isShown(handout));
    const [chosen, setChosen] = useState(new Set(handout.shownTo?.map(reader => reader.username)));
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");

    useEffect(() => {
        let cancelled = false;
        getCampaignMembers(campaignId)
            .then(members => {
                if (!cancelled) {
                    setPlayers(members.filter(member => member.role === "PLAYER"));
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load the players."));
                }
            });
        return () => {
            cancelled = true;
        };
    }, [campaignId]);

    // Someone may have left since the form was opened.
    const names = (players ?? []).map(player => player.username).filter(username => chosen.has(username));
    const nobody = !everyone && names.length === 0;

    async function save(toEveryone: boolean, usernames: string[]) {
        setBusy(true);
        setError("");
        try {
            onSaved(await showHandout(campaignId, handout.id, toEveryone, usernames));
        } catch (err) {
            setError(getErrorMessage(err, "Could not show the handout."));
            setBusy(false);
        }
    }

    return (
        <form
            onSubmit={event => {
                event.preventDefault();
                void save(everyone, everyone ? [] : names);
            }}
            className="mt-3 space-y-3 rounded-lg border border-zinc-200 bg-zinc-50 p-3 text-sm dark:border-zinc-800 dark:bg-zinc-900"
        >
            <fieldset className="space-y-2">
                <legend className="sr-only">Who gets {handout.title}</legend>
                <label className="flex items-center gap-2">
                    <input type="radio" name="who" checked={everyone} onChange={() => setEveryone(true)} />
                    Everyone, also players who join later
                </label>
                <label className="flex items-center gap-2">
                    <input type="radio" name="who" checked={!everyone} onChange={() => setEveryone(false)} />
                    Only these players
                </label>
                {!everyone && (
                    <div className="flex flex-wrap gap-x-4 gap-y-1 pl-6">
                        {players?.length === 0 && <p className="text-zinc-500">This campaign has no players yet.</p>}
                        {players?.map(player => (
                            <label key={player.username} className="flex items-center gap-2">
                                <input
                                    type="checkbox"
                                    checked={chosen.has(player.username)}
                                    onChange={event => {
                                        const next = new Set(chosen);
                                        if (event.target.checked) {
                                            next.add(player.username);
                                        } else {
                                            next.delete(player.username);
                                        }
                                        setChosen(next);
                                    }}
                                />
                                {player.displayName ?? player.username}
                            </label>
                        ))}
                    </div>
                )}
            </fieldset>

            <p className="text-xs text-zinc-500">
                It opens on the live page of those who don't have it yet. Nobody else is told, and those who lose it can't open it any more.
            </p>
            {error && <p className="text-red-500" role="alert">{error}</p>}

            <div className="flex justify-end gap-2">
                {isShown(handout) && (
                    <button
                        type="button"
                        onClick={() => void save(false, [])}
                        disabled={busy}
                        className="mr-auto rounded-md px-3 py-1.5 text-red-600 hover:bg-red-50 disabled:opacity-50 dark:hover:bg-red-950"
                    >
                        Take back from all
                    </button>
                )}
                <button type="button" onClick={onCancel} disabled={busy} className="rounded-md px-3 py-1.5 text-zinc-600 hover:bg-zinc-200 dark:text-zinc-400 dark:hover:bg-zinc-800">
                    Cancel
                </button>
                <button
                    type="submit"
                    disabled={busy || nobody || (!everyone && !players)}
                    className="rounded-md bg-indigo-600 px-3 py-1.5 text-white hover:bg-indigo-500 disabled:opacity-50"
                >
                    {isShown(handout) ? "Save" : "Show"}
                </button>
            </div>
        </form>
    );
}
