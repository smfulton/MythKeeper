import { api } from "../../../../api/client";

import type { QuestRequest, QuestResponse } from "../types/quest";

const base = (campaignId: string) => `/v1/campaigns/${campaignId}/quests`;

/** Active quests first, then completed, then failed. */
export async function getQuests(campaignId: string): Promise<QuestResponse[]> {
    const response = await api.get<QuestResponse[]>(base(campaignId));
    return response.data;
}

export async function createQuest(campaignId: string, request: QuestRequest): Promise<QuestResponse> {
    const response = await api.post<QuestResponse>(base(campaignId), request);
    return response.data;
}

export async function updateQuest(
    campaignId: string,
    questId: string,
    request: QuestRequest
): Promise<QuestResponse> {
    const response = await api.put<QuestResponse>(`${base(campaignId)}/${questId}`, request);
    return response.data;
}

export async function deleteQuest(campaignId: string, questId: string): Promise<void> {
    await api.delete(`${base(campaignId)}/${questId}`);
}
