import { useEffect, useState } from "react";
import { useParams, Link } from "react-router-dom";

import {
    getCampaign
} from "../services/campaignService";

import CampaignMembers from "../components/CampaignMembers";

import type {
    CampaignResponse
} from "../types/campaign";


export default function CampaignWorkspace() {

    const { id } = useParams();


    const [campaign, setCampaign] =
        useState<CampaignResponse | null>(null);


    const [loading, setLoading] =
        useState(true);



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

            } finally {

                setLoading(false);

            }

        }


        loadCampaign();

    }, [id]);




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

            {/* Header */}

            <section>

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

            </section>




            {/* Members */}

            <section>

                <CampaignMembers
                    campaignId={
                        campaign.id
                    }
                />

            </section>





            {/* Campaign Sections */}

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