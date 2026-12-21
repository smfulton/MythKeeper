import type { CampaignResponse } from "../types/campaign";

import { byStatus } from "../utils/campaignStatus";
import CampaignCard from "./CampaignCard";


interface Props {

    campaigns: CampaignResponse[];

}



export default function CampaignPreviewList({
    campaigns
}: Props) {


    const previewCampaigns =
        byStatus(campaigns).active.slice(0, 3);



    return (

        <div
            className="
                space-y-4
            "
        >

            {
                previewCampaigns.map(
                    campaign => (

                        <CampaignCard
                            key={campaign.id}
                            campaign={campaign}
                        />

                    )
                )
            }


        </div>

    );
}