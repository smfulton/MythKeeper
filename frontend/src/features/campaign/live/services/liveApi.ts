import { api } from "../../../../api/client";

import type { LiveMessageResponse, LiveStateResponse } from "../types/live";

const base = (campaignId: number) => `/v1/campaigns/${campaignId}/live`;

export async function getLiveState(campaignId: number): Promise<LiveStateResponse> {
    const response = await api.get<LiveStateResponse>(base(campaignId));
    return response.data;
}

/** Continues the given session log entry, or creates the next one when gameSessionId is null. */
export async function startLiveSession(
    campaignId: number,
    gameSessionId: number | null,
    title?: string
): Promise<LiveStateResponse> {
    const response = await api.post<LiveStateResponse>(base(campaignId), { gameSessionId, title: title ?? null });
    return response.data;
}

export async function endLiveSession(campaignId: number): Promise<void> {
    await api.post(`${base(campaignId)}/end`);
}

export async function postLiveMessage(campaignId: number, text: string): Promise<LiveMessageResponse> {
    const response = await api.post<LiveMessageResponse>(`${base(campaignId)}/messages`, { text });
    return response.data;
}
