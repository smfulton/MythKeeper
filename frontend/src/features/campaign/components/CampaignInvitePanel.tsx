import { useState } from "react";

import {
    type CampaignInviteResponse,
    createCampaignInvite
} from "../services/campaignService";

interface Props {
    campaignId: number;
}

export default function CampaignInvitePanel({
    campaignId
}: Props) {

    const [invite, setInvite] =
        useState<CampaignInviteResponse | null>(null);

    const [loading, setLoading] =
        useState(false);

    async function handleCreateInvite() {

        setLoading(true);

        try {

            const response =
                await createCampaignInvite(
                    campaignId
                );

            setInvite(response);

        } finally {

            setLoading(false);
        }
    }

    async function handleCopy() {

        if (!invite) {
            return;
        }

        await navigator.clipboard.writeText(
            invite.inviteCode
        );
    }

    return (
        <div
            className="
                rounded-xl
                border
                border-zinc-200
                p-4
                dark:border-zinc-800
            "
        >

            <h2
                className="
                    text-lg
                    font-semibold
                "
            >
                Invite Players
            </h2>

            <button
                onClick={handleCreateInvite}
                disabled={loading}
                className="
                    mt-4
                    rounded-md
                    bg-indigo-600
                    px-4
                    py-2
                    text-white
                "
            >
                {loading
                    ? "Creating..."
                    : "Generate Invite"}
            </button>

            {invite && (
                <div
                    className="mt-4"
                >
                    <p
                        className="text-sm"
                    >
                        Share this code:
                    </p>

                    <div
                        className="
                            mt-2
                            flex
                            items-center
                            gap-2
                        "
                    >
                        <code
                            className="
                                rounded
                                bg-zinc-100
                                px-3
                                py-2
                                dark:bg-zinc-800
                            "
                        >
                            {invite.inviteCode}
                        </code>

                        <button
                            onClick={handleCopy}
                            className="
                                rounded-md
                                border
                                px-3
                                py-2
                            "
                        >
                            Copy
                        </button>
                    </div>
                </div>
            )}

        </div>
    );
}