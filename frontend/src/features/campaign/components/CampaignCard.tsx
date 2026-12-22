import { Link } from "react-router-dom";

import type { CampaignResponse } from "../types/campaign";
import { campaignPath } from "../utils/campaignPaths";
import { statusLabel } from "../utils/campaignStatus";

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
                className="card transition hover:-translate-y-1 hover:shadow-md"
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
                    {campaign.sample && (
                        <span className="ml-2 rounded-full bg-indigo-100 px-2 py-0.5 align-middle text-xs font-medium text-indigo-700 dark:bg-indigo-950 dark:text-indigo-300">
                            Sample
                        </span>
                    )}
                    {campaign.status !== "ACTIVE" && (
                        <span className="ml-2 rounded-full bg-zinc-200 px-2 py-0.5 align-middle text-xs font-medium text-zinc-600 dark:bg-zinc-800 dark:text-zinc-400">
                            {statusLabel(campaign.status)}
                        </span>
                    )}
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