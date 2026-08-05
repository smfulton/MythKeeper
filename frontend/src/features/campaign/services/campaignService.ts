import { api } from "../../../api/client";

import type {
    CampaignResponse,
    CreateCampaignRequest
} from "../types/campaign";



export async function getCampaigns()
: Promise<CampaignResponse[]> {

    const response =
        await api.get<CampaignResponse[]>(
            "/v1/campaigns"
        );

    return response.data;
}



export async function getCampaign(
    id: number
)
: Promise<CampaignResponse> {

    const response =
        await api.get<CampaignResponse>(
            `/v1/campaigns/${id}`
        );

    return response.data;
}



export async function createCampaign(
    request: CreateCampaignRequest
)
: Promise<CampaignResponse> {

    const response =
        await api.post<CampaignResponse>(
            "/v1/campaigns",
            request
        );

    return response.data;
}

export async function getCampaignMembers(
    campaignId: number
) {

    const response =
        await api.get(
            `/v1/campaigns/${campaignId}/members`
        );

    return response.data;
}