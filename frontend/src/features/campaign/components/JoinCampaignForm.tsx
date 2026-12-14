import {
    FormEvent,
    useState
} from "react";

import {
    joinCampaign
} from "../services/campaignService";

interface Props {
    onJoined: () => void;
}

export default function JoinCampaignForm({
    onJoined
}: Props) {

    const [inviteCode, setInviteCode] =
        useState("");

    const [loading, setLoading] =
        useState(false);

    const [error, setError] =
        useState("");

    async function handleSubmit(
        e: FormEvent
    ) {

        e.preventDefault();

        setError("");
        setLoading(true);

        try {

            await joinCampaign(
                inviteCode
                    .trim()
                    .toUpperCase()
            );

            setInviteCode("");

            onJoined();

        } catch {

            setError(
                "Invalid invite code."
            );

        } finally {

            setLoading(false);
        }
    }

    return (
        <form
            onSubmit={handleSubmit}
        >

            <input
                value={inviteCode}
                onChange={e =>
                    setInviteCode(
                        e.target.value
                    )
                }
                placeholder="Invite Code"
                className="
                    rounded-md
                    border
                    px-3
                    py-2
                "
            />

            <button
                type="submit"
                disabled={loading}
                className="
                    ml-2
                    rounded-md
                    bg-indigo-600
                    px-4
                    py-2
                    text-white
                "
            >
                Join
            </button>

            {error && (
                <p
                    className="
                        mt-2
                        text-red-500
                    "
                >
                    {error}
                </p>
            )}

        </form>
    );
}