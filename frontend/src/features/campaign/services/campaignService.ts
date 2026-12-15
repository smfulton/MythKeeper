import { api } from "../../../api/client";

import type {
    CampaignInviteResponse,
    CampaignMemberResponse,
    CampaignResponse,
    CampaignRole,
    CreateCampaignRequest,
    CreateInviteRequest,
    UpdateCampaignRequest
} from "../types/campaign";

export async function getCampaigns(): Promise<CampaignResponse[]> {
    const response = await api.get<CampaignResponse[]>("/v1/campaigns");
    return response.data;
}

export async function getCampaign(id: number): Promise<CampaignResponse> {
    const response = await api.get<CampaignResponse>(`/v1/campaigns/${id}`);
    return response.data;
}

export async function createCampaign(
    request: CreateCampaignRequest
): Promise<CampaignResponse> {
    const response = await api.post<CampaignResponse>("/v1/campaigns", request);
    return response.data;
}

export async function updateCampaign(
    id: number,
    request: UpdateCampaignRequest
): Promise<CampaignResponse> {
    const response = await api.put<CampaignResponse>(`/v1/campaigns/${id}`, request);
    return response.data;
}

export async function deleteCampaign(id: number): Promise<void> {
    await api.delete(`/v1/campaigns/${id}`);
}

export async function getCampaignMembers(
    campaignId: number
): Promise<CampaignMemberResponse[]> {
    const response = await api.get<CampaignMemberResponse[]>(
        `/v1/campaigns/${campaignId}/members`
    );
    return response.data;
}

export async function updateMemberRole(
    campaignId: number,
    username: string,
    role: Exclude<CampaignRole, "OWNER">
): Promise<CampaignMemberResponse> {
    const response = await api.patch<CampaignMemberResponse>(
        `/v1/campaigns/${campaignId}/members/${encodeURIComponent(username)}`,
        { role }
    );
    return response.data;
}

/** Removes a member; pass your own username to leave the campaign. */
export async function removeMember(campaignId: number, username: string): Promise<void> {
    await api.delete(`/v1/campaigns/${campaignId}/members/${encodeURIComponent(username)}`);
}

export async function getCampaignInvites(
    campaignId: number
): Promise<CampaignInviteResponse[]> {
    const response = await api.get<CampaignInviteResponse[]>(
        `/v1/campaigns/${campaignId}/invites`
    );
    return response.data;
}

export async function createCampaignInvite(
    campaignId: number,
    request?: CreateInviteRequest
): Promise<CampaignInviteResponse> {
    const response = await api.post<CampaignInviteResponse>(
        `/v1/campaigns/${campaignId}/invites`,
        request ?? {}
    );
    return response.data;
}

export async function revokeCampaignInvite(
    campaignId: number,
    inviteId: number
): Promise<void> {
    await api.delete(`/v1/campaigns/${campaignId}/invites/${inviteId}`);
}

export async function joinCampaign(inviteCode: string): Promise<CampaignResponse> {
    const response = await api.post<CampaignResponse>("/v1/campaigns/join", {
        inviteCode
    });
    return response.data;
}
