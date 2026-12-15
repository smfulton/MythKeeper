import { useEffect, useState } from "react";
import { Link } from "react-router-dom";

import Card from "../../../components/ui/Card";

import CampaignPreviewList from "../../campaign/components/CampaignPreviewList";

import {
    getCampaigns
} from "../../campaign/services/campaignService";

import type {
    CampaignResponse
} from "../../campaign/types/campaign";


export default function Dashboard() {


    const [campaigns, setCampaigns] =
        useState<CampaignResponse[]>([]);



    useEffect(() => {

        async function loadCampaigns() {

            const data =
                await getCampaigns();

            setCampaigns(data);

        }


        loadCampaigns();

    }, []);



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
                    Welcome back
                </h1>


                <p
                    className="
                        text-zinc-600
                        dark:text-zinc-400
                    "
                >
                    Manage your campaigns and adventures.
                </p>

            </section>



            {/* Summary Cards */}

            <div
                className="
                    grid
                    gap-6

                    md:grid-cols-2
                    lg:grid-cols-3
                "
            >

                <Card>
                    <h2
                        className="
                            text-sm
                            text-zinc-500
                        "
                    >
                        Campaigns
                    </h2>

                    <p
                        className="
                            mt-2
                            text-3xl
                            font-bold
                        "
                    >
                        {campaigns.length}
                    </p>

                </Card>



                <Card>
                    <h2
                        className="
                            text-sm
                            text-zinc-500
                        "
                    >
                        Characters
                    </h2>

                    <p
                        className="
                            mt-2
                            text-3xl
                            font-bold
                        "
                    >
                        0
                    </p>

                </Card>



                <Card>
                    <h2
                        className="
                            text-sm
                            text-zinc-500
                        "
                    >
                        Sessions
                    </h2>

                    <p
                        className="
                            mt-2
                            text-3xl
                            font-bold
                        "
                    >
                        0
                    </p>

                </Card>


            </div>




            {/* Recent Campaigns */}

            <section>

                <div
                    className="
                        mb-4
                        flex
                        items-center
                        justify-between
                    "
                >

                    <h2
                        className="
                            text-xl
                            font-semibold
                            text-zinc-900
                            dark:text-zinc-100
                        "
                    >
                        Recent Campaigns
                    </h2>


                    <Link
                        to="/campaigns"
                        className="
                            text-sm
                            text-zinc-500
                            hover:text-zinc-900
                            dark:hover:text-zinc-100
                        "
                    >
                        View All
                    </Link>

                </div>



                {
                    campaigns.length > 0 ? (

                        <CampaignPreviewList
                            campaigns={campaigns}
                        />

                    ) : (

                        <div
                            className="
                                rounded-xl
                                border
                                border-dashed
                                border-zinc-300
                                p-6
                                text-center

                                dark:border-zinc-700
                            "
                        >

                            <p
                                className="
                                    text-zinc-500
                                "
                            >
                                No campaigns created yet.
                            </p>

                        </div>

                    )
                }


            </section>


        </div>

    );
}