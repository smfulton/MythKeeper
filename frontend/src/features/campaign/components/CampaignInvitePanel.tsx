import { useState } from "react";

import { getErrorMessage } from "../../../api/client";
import { createCampaignInvite } from "../services/campaignService";
import type { CampaignInviteResponse } from "../types/campaign";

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

    const [error, setError] =
        useState("");

    const [copied, setCopied] =
        useState(false);

    async function handleCreateInvite() {

        setLoading(true);
        setError("");
        setCopied(false);

        try {

            const response =
                await createCampaignInvite(
                    campaignId
                );

            setInvite(response);

        } catch (err) {

            setError(getErrorMessage(err, "Could not create an invite."));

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

        setCopied(true);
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

            {error && (
                <p className="mt-2 text-sm text-red-500">{error}</p>
            )}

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
                            {copied ? "Copied" : "Copy"}
                        </button>
                    </div>

                    {invite.expiresAt && (
                        <p className="mt-2 text-xs text-zinc-500">
                            Expires {new Date(invite.expiresAt).toLocaleString()}
                        </p>
                    )}
                </div>
            )}

        </div>
    );
}