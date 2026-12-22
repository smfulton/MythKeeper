import { type FormEvent, useState } from "react";

import { getErrorMessage } from "../../../api/client";
import { codeIn } from "../invites/invitation";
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

        const code = codeIn(inviteCode);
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
                    placeholder="Invite code or link"
                    maxLength={300}
                    className="field"
                />

                <button
                    type="submit"
                    disabled={loading || inviteCode.trim().length === 0}
                    className="btn btn-primary"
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
