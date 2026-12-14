import { useEffect, useState } from "react";

import CampaignCard from "../components/CampaignCard";
import CampaignForm from "../components/CampaignForm";

import {
    getCampaigns,
    createCampaign
} from "../services/campaignService";

import type {
    CampaignResponse,
    CreateCampaignRequest
} from "../types/campaign";
import JoinCampaignForm from "../components/JoinCampaignForm";


export default function CampaignDashboard() {

    const [campaigns, setCampaigns] =
        useState<CampaignResponse[]>([]);

    const [loading, setLoading] =
        useState(true);

    const [showCreate, setShowCreate] =
        useState(false);

    const [editing, setEditing] =
        useState(false);

    const [name, setName] =
        useState("");

    const [system, setSystem] =
        useState("");

    const [description, setDescription] =
        useState("");

    async function loadCampaigns() {

        try {

            setLoading(true);

            const data =
                await getCampaigns();

            setCampaigns(data);
            setName(data.name);
            setSystem(data.system ?? "");
            setDescription(data.description ?? "");

        } finally {

            setLoading(false);

        }
    }



    useEffect(() => {

        loadCampaigns();

    }, []);




    async function handleCreate(
        request: CreateCampaignRequest
    ) {

        await createCampaign(request);

        await loadCampaigns();

        setShowCreate(false);

    }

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

    return (

        <div
            className="
                space-y-8
                p-6
            "
        >

            <div
                className="
                    flex
                    items-center
                    justify-between
                "
            >

                <div>

                    <h1
                        className="
                            text-3xl
                            font-bold
                            text-zinc-900
                            dark:text-zinc-100
                        "
                    >
                        My Campaigns
                    </h1>


                    <p
                        className="
                            mt-2
                            text-zinc-500
                        "
                    >
                        Create and manage your tabletop campaigns.
                    </p>

                </div>



                <button
                    onClick={() =>
                        setShowCreate(!showCreate)
                    }
                    className="
                        rounded-lg
                        bg-zinc-900
                        px-4
                        py-2
                        text-sm
                        font-medium
                        text-white
                        hover:bg-zinc-700

                        dark:bg-zinc-100
                        dark:text-zinc-900
                    "
                >

                    {
                        showCreate
                            ? "Cancel"
                            : "New Campaign"
                    }

                </button>


            </div>



            {
                showCreate && (

                    <CampaignForm
                        onCreate={handleCreate}
                    />

                )
            }




            <section>

                <h2
                    className="
                        mb-4
                        text-xl
                        font-semibold
                        text-zinc-900
                        dark:text-zinc-100
                    "
                >
                    Campaign List
                </h2>



                {
                    loading && (

                        <p className="text-zinc-500">
                            Loading campaigns...
                        </p>

                    )
                }



                {
                    !loading &&
                    campaigns.length === 0 && (

                        <div
                            className="
                                rounded-xl
                                border
                                border-dashed
                                border-zinc-300
                                p-8
                                text-center

                                dark:border-zinc-700
                            "
                        >

                            <p
                                className="
                                    text-zinc-500
                                "
                            >
                                No campaigns yet. Create your first one!
                            </p>

                        </div>

                    )
                }


                <JoinCampaignForm
                    onJoined={loadCampaigns}
                />

                <div
                    className="
                        mt-4
                        grid
                        gap-4
                        md:grid-cols-2
                        xl:grid-cols-3
                    "
                >

                    {
                        campaigns.map(
                            campaign => (

                                <CampaignCard
                                    key={campaign.id}
                                    campaign={campaign}
                                />

                            )
                        )
                    }

                </div>


            </section>


        </div>

    );
}