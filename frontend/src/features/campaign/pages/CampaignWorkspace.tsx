import { useEffect, useState } from "react";
import { useParams, Link } from "react-router-dom";

import {
    getCampaign,
    updateCampaign
} from "../services/campaignService";

import CampaignMembers from "../components/CampaignMembers";
import CampaignInvitePanel from "../components/CampaignInvitePanel";

import type {
    CampaignResponse
} from "../types/campaign";

export default function CampaignWorkspace() {

    const { id } = useParams();

    const [campaign, setCampaign] =
        useState<CampaignResponse | null>(null);

    const [loading, setLoading] =
        useState(true);

    const [editing, setEditing] =
        useState(false);

    const [name, setName] =
        useState("");

    const [system, setSystem] =
        useState("");

    const [description, setDescription] =
        useState("");

    useEffect(() => {

        async function loadCampaign() {

            if (!id) {
                return;
            }

            try {

                const data =
                    await getCampaign(
                        Number(id)
                    );

                setCampaign(data);

                setName(
                    data.name
                );

                setSystem(
                    data.system ?? ""
                );

                setDescription(
                    data.description ?? ""
                );

            } finally {

                setLoading(false);

            }
        }

        loadCampaign();

    }, [id]);

    async function handleSave() {

        if (!campaign) {
            return;
        }

        const updated =
            await updateCampaign(
                campaign.id,
                {
                    name,
                    system,
                    description
                }
            );

        setCampaign(updated);

        setEditing(false);
    }

    function handleCancel() {

        if (!campaign) {
            return;
        }

        setName(
            campaign.name
        );

        setSystem(
            campaign.system ?? ""
        );

        setDescription(
            campaign.description ?? ""
        );

        setEditing(false);
    }

    if (loading) {

        return (
            <div className="p-6 text-zinc-500">
                Loading campaign...
            </div>
        );
    }

    if (!campaign) {

        return (

            <div className="p-6">

                <h1
                    className="
                        text-xl
                        font-semibold
                    "
                >
                    Campaign not found
                </h1>

                <Link
                    to="/campaigns"
                    className="
                        mt-4
                        inline-block
                        text-sm
                        text-zinc-500
                        hover:text-zinc-900
                    "
                >
                    Return to campaigns
                </Link>

            </div>

        );
    }

    return (

        <div
            className="
                mx-auto
                w-full
                max-w-7xl
                space-y-8
                p-6
            "
        >

            <section>

                {editing &&
                campaign.role === "OWNER" ? (

                    <div className="space-y-4">

                        <input
                            value={name}
                            onChange={e =>
                                setName(
                                    e.target.value
                                )
                            }
                            className="
                                w-full
                                rounded-md
                                border
                                border-zinc-300
                                px-3
                                py-2
                            "
                            placeholder="Campaign Name"
                        />

                        <input
                            value={system}
                            onChange={e =>
                                setSystem(
                                    e.target.value
                                )
                            }
                            className="
                                w-full
                                rounded-md
                                border
                                border-zinc-300
                                px-3
                                py-2
                            "
                            placeholder="Game System"
                        />

                        <textarea
                            rows={6}
                            value={description}
                            onChange={e =>
                                setDescription(
                                    e.target.value
                                )
                            }
                            className="
                                w-full
                                rounded-md
                                border
                                border-zinc-300
                                px-3
                                py-2
                            "
                            placeholder="Campaign Description"
                        />

                        <div
                            className="
                                flex
                                gap-2
                            "
                        >

                            <button
                                onClick={handleSave}
                                className="
                                    rounded-md
                                    bg-indigo-600
                                    px-4
                                    py-2
                                    text-white
                                "
                            >
                                Save Changes
                            </button>

                            <button
                                onClick={handleCancel}
                                className="
                                    rounded-md
                                    border
                                    border-zinc-300
                                    px-4
                                    py-2
                                "
                            >
                                Cancel
                            </button>

                        </div>

                    </div>

                ) : (

                    <>

                        <h1
                            className="
                                text-3xl
                                font-bold
                                text-zinc-900
                                dark:text-zinc-100
                            "
                        >
                            {campaign.name}
                        </h1>

                        <p
                            className="
                                mt-2
                                text-zinc-500
                            "
                        >
                            {campaign.system}
                        </p>

                        <p
                            className="
                                mt-4
                                max-w-3xl
                                text-zinc-600
                                dark:text-zinc-400
                            "
                        >
                            {campaign.description}
                        </p>

                        {campaign.role === "OWNER" && (

                            <button
                                onClick={() =>
                                    setEditing(true)
                                }
                                className="
                                    mt-4
                                    rounded-md
                                    bg-indigo-600
                                    px-4
                                    py-2
                                    text-white
                                "
                            >
                                Edit Campaign
                            </button>

                        )}

                    </>

                )}

            </section>

            <section className="space-y-4">

                <CampaignMembers
                    campaignId={
                        campaign.id
                    }
                />

                {campaign.role === "OWNER" && (

                    <CampaignInvitePanel
                        campaignId={
                            campaign.id
                        }
                    />

                )}

            </section>

            <div
                className="
                    grid
                    gap-6
                    md:grid-cols-2
                    lg:grid-cols-3
                "
            >

                <WorkspaceCard
                    title="Characters"
                    description="Manage player characters and NPCs."
                />

                <WorkspaceCard
                    title="Sessions"
                    description="Track adventures, notes, and session history."
                />

                <WorkspaceCard
                    title="Locations"
                    description="Store places, maps, and important locations."
                />

            </div>

        </div>

    );
}

interface WorkspaceCardProps {

    title: string;

    description: string;

}

function WorkspaceCard({
    title,
    description
}: WorkspaceCardProps) {

    return (

        <div
            className="
                rounded-xl
                border
                border-zinc-200
                bg-white
                p-6
                shadow-sm
                dark:border-zinc-800
                dark:bg-zinc-950
            "
        >

            <h2
                className="
                    text-lg
                    font-semibold
                    text-zinc-900
                    dark:text-zinc-100
                "
            >
                {title}
            </h2>

            <p
                className="
                    mt-2
                    text-sm
                    text-zinc-500
                "
            >
                {description}
            </p>

            <p
                className="
                    mt-4
                    text-xs
                    text-zinc-400
                "
            >
                Coming soon
            </p>

        </div>

    );
}