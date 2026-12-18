import { api } from "../../../../api/client";

import type { NpcRequest, NpcResponse } from "../types/npc";

const base = (campaignId: string) => `/v1/campaigns/${campaignId}/npcs`;

export async function getNpcs(campaignId: string): Promise<NpcResponse[]> {
    const response = await api.get<NpcResponse[]>(base(campaignId));
    return response.data;
}

export async function createNpc(campaignId: string, request: NpcRequest): Promise<NpcResponse> {
    const response = await api.post<NpcResponse>(base(campaignId), request);
    return response.data;
}

export async function updateNpc(
    campaignId: string,
    npcId: string,
    request: NpcRequest
): Promise<NpcResponse> {
    const response = await api.put<NpcResponse>(`${base(campaignId)}/${npcId}`, request);
    return response.data;
}

export async function deleteNpc(campaignId: string, npcId: string): Promise<void> {
    await api.delete(`${base(campaignId)}/${npcId}`);
}
