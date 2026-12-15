import { api } from "../../../../api/client";

import type { NpcRequest, NpcResponse } from "../types/npc";

const base = (campaignId: number) => `/v1/campaigns/${campaignId}/npcs`;

export async function getNpcs(campaignId: number): Promise<NpcResponse[]> {
    const response = await api.get<NpcResponse[]>(base(campaignId));
    return response.data;
}

export async function createNpc(campaignId: number, request: NpcRequest): Promise<NpcResponse> {
    const response = await api.post<NpcResponse>(base(campaignId), request);
    return response.data;
}

export async function updateNpc(
    campaignId: number,
    npcId: number,
    request: NpcRequest
): Promise<NpcResponse> {
    const response = await api.put<NpcResponse>(`${base(campaignId)}/${npcId}`, request);
    return response.data;
}

export async function deleteNpc(campaignId: number, npcId: number): Promise<void> {
    await api.delete(`${base(campaignId)}/${npcId}`);
}
