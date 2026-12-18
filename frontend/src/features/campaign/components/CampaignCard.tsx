import { Link } from "react-router-dom";

import type { CampaignResponse } from "../types/campaign";
import { campaignPath } from "../utils/campaignPaths";

interface Props {
    campaign: CampaignResponse;
}



export default function CampaignCard({
    campaign
}: Props) {

    return (

        <Link
            to={campaignPath(campaign)}
            className="
                block
            "
        >

            <div
                className="
                    rounded-xl
                    border
                    border-zinc-200
                    bg-white
                    p-5
                    shadow-sm
                    transition

                    hover:-translate-y-1
                    hover:shadow-md

                    dark:border-zinc-800
                    dark:bg-zinc-950
                "
            >

                <h3
                    className="
                        text-lg
                        font-semibold
                        text-zinc-900

                        dark:text-zinc-100
                    "
                >
                    {campaign.name}
                </h3>



                <p
                    className="
                        text-sm
                        text-zinc-500
                    "
                >
                    {campaign.system}
                </p>



                <p
                    className="
                        mt-4
                        text-sm
                        text-zinc-600

                        dark:text-zinc-400
                    "
                >
                    {campaign.description}
                </p>


                <div
                    className="
                        mt-5
                        text-xs
                        text-zinc-400
                    "
                >
                    Open Campaign →
                </div>


            </div>

        </Link>

    );
}