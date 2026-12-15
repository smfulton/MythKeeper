import { api } from "../../../../api/client";

import type { QuestRequest, QuestResponse } from "../types/quest";

const base = (campaignId: number) => `/v1/campaigns/${campaignId}/quests`;

/** Active quests first, then completed, then failed. */
export async function getQuests(campaignId: number): Promise<QuestResponse[]> {
    const response = await api.get<QuestResponse[]>(base(campaignId));
    return response.data;
}

export async function createQuest(campaignId: number, request: QuestRequest): Promise<QuestResponse> {
    const response = await api.post<QuestResponse>(base(campaignId), request);
    return response.data;
}

export async function updateQuest(
    campaignId: number,
    questId: number,
    request: QuestRequest
): Promise<QuestResponse> {
    const response = await api.put<QuestResponse>(`${base(campaignId)}/${questId}`, request);
    return response.data;
}

export async function deleteQuest(campaignId: number, questId: number): Promise<void> {
    await api.delete(`${base(campaignId)}/${questId}`);
}
