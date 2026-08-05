import type { CampaignResponse } from "../types/campaign";

import CampaignCard from "./CampaignCard";


interface Props {

    campaigns: CampaignResponse[];

}



export default function CampaignPreviewList({
    campaigns
}: Props) {


    const previewCampaigns =
        campaigns.slice(0, 3);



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