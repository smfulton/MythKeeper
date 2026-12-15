import { api } from "../../../../api/client";

import type { GameSessionRequest, GameSessionResponse } from "../types/session";

const base = (campaignId: number) => `/v1/campaigns/${campaignId}/sessions`;

export async function getSessions(campaignId: number): Promise<GameSessionResponse[]> {
    const response = await api.get<GameSessionResponse[]>(base(campaignId));
    return response.data;
}

export async function createSession(
    campaignId: number,
    request: GameSessionRequest
): Promise<GameSessionResponse> {
    const response = await api.post<GameSessionResponse>(base(campaignId), request);
    return response.data;
}

export async function updateSession(
    campaignId: number,
    sessionId: number,
    request: GameSessionRequest
): Promise<GameSessionResponse> {
    const response = await api.put<GameSessionResponse>(`${base(campaignId)}/${sessionId}`, request);
    return response.data;
}

export async function deleteSession(campaignId: number, sessionId: number): Promise<void> {
    await api.delete(`${base(campaignId)}/${sessionId}`);
}
