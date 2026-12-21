import { api } from "../../../../api/client";

import type { SessionZero, SessionZeroRequest } from "../types/sessionZero";

const base = (campaignId: string) => `/v1/campaigns/${campaignId}/session-zero`;

export async function getSessionZero(campaignId: string): Promise<SessionZero> {
    return (await api.get<SessionZero>(base(campaignId))).data;
}

export async function writeSessionZero(campaignId: string, request: SessionZeroRequest): Promise<SessionZero> {
    return (await api.put<SessionZero>(base(campaignId), request)).data;
}

export async function acceptSessionZero(campaignId: string, version: number): Promise<SessionZero> {
    return (await api.post<SessionZero>(`${base(campaignId)}/accept`, { version })).data;
}
