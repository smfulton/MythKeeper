import { type FormEvent, useState } from "react";

import { getErrorMessage } from "../../../api/client";
import { joinCampaign } from "../services/campaignService";

interface Props {
    onJoined: () => void;
}

export default function JoinCampaignForm({ onJoined }: Props) {

    const [inviteCode, setInviteCode] = useState("");
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");

    async function handleSubmit(e: FormEvent) {
        e.preventDefault();

        const code = inviteCode.trim().toUpperCase();
        if (!code) {
            return;
        }

        setError("");
        setLoading(true);

        try {
            await joinCampaign(code);
            setInviteCode("");
            onJoined();
        } catch (err) {
            // The server says why: a wrong or expired code, already a member, or a campaign that is over.
            setError(getErrorMessage(err, "Could not join with that invite code."));
        } finally {
            setLoading(false);
        }
    }

    return (
        <form onSubmit={handleSubmit}>
            <div className="flex gap-2">
                <input
                    value={inviteCode}
                    onChange={e => setInviteCode(e.target.value)}
                    placeholder="Invite code"
                    maxLength={32}
                    className="
                        rounded-md border border-zinc-300 bg-white px-3 py-2 uppercase
                        text-zinc-900 placeholder:normal-case placeholder:text-zinc-400
                        dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100
                    "
                />

                <button
                    type="submit"
                    disabled={loading || inviteCode.trim().length === 0}
                    className="
                        rounded-md bg-indigo-600 px-4 py-2 text-white hover:bg-indigo-500
                        disabled:cursor-not-allowed disabled:opacity-50
                    "
                >
                    {loading ? "Joining..." : "Join"}
                </button>
            </div>

            {error && (
                <p className="mt-2 text-sm text-red-500">
                    {error}
                </p>
            )}
        </form>
    );
}
