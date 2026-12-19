import { api } from "../../../../api/client";

import type { GameSessionRequest, GameSessionResponse, SessionChatResponse, SessionRecapResponse } from "../types/session";

const base = (campaignId: string) => `/v1/campaigns/${campaignId}/sessions`;

export async function getSessions(campaignId: string): Promise<GameSessionResponse[]> {
    const response = await api.get<GameSessionResponse[]>(base(campaignId));
    return response.data;
}

/** A page of the entry's live chat, rolls and notes: the newest, or those before a message. */
export async function getSessionChat(
    campaignId: string,
    sessionId: string,
    before?: string
): Promise<SessionChatResponse> {
    const response = await api.get<SessionChatResponse>(`${base(campaignId)}/${sessionId}/messages`, { params: { before } });
    return response.data;
}

/** Drafts a summary from the entry's public notes, for the GM to edit. */
export async function getSessionRecap(campaignId: string, sessionId: string): Promise<SessionRecapResponse> {
    const response = await api.get<SessionRecapResponse>(`${base(campaignId)}/${sessionId}/recap`);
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
