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

export interface CampaignInviteResponse {
    inviteCode: string;
    role: string;
    expiresAt: string | null;
    createdAt: string;
}

export async function createCampaignInvite(
    campaignId: number
): Promise<CampaignInviteResponse> {

    const response =
        await api.post<CampaignInviteResponse>(
            `/v1/campaigns/${campaignId}/invites`
        );

    return response.data;
}

export async function joinCampaign(
    inviteCode: string
): Promise<CampaignResponse> {

    const response =
        await api.post<CampaignResponse>(
            "/v1/campaigns/join",
            {
                inviteCode
            }
        );

    return response.data;
}

export interface UpdateCampaignRequest {
    name: string;
    description: string;
    system: string;
}

export async function updateCampaign(
    id: number,
    request: UpdateCampaignRequest
): Promise<CampaignResponse> {

    const response =
        await api.put<CampaignResponse>(
            `/v1/campaigns/${id}`,
            request
        );

    return response.data;
}