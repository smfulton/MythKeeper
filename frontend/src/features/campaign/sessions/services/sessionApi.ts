import { api } from "../../../../api/client";

import type { GameSessionRequest, GameSessionResponse } from "../types/session";

const base = (campaignId: string) => `/v1/campaigns/${campaignId}/sessions`;

export async function getSessions(campaignId: string): Promise<GameSessionResponse[]> {
    const response = await api.get<GameSessionResponse[]>(base(campaignId));
    return response.data;
}

export async function createSession(
    campaignId: string,
    request: GameSessionRequest
): Promise<GameSessionResponse> {
    const response = await api.post<GameSessionResponse>(base(campaignId), request);
    return response.data;
}

export async function updateSession(
    campaignId: string,
    sessionId: string,
    request: GameSessionRequest
): Promise<GameSessionResponse> {
    const response = await api.put<GameSessionResponse>(`${base(campaignId)}/${sessionId}`, request);
    return response.data;
}

export async function deleteSession(campaignId: string, sessionId: string): Promise<void> {
    await api.delete(`${base(campaignId)}/${sessionId}`);
}
