import { api } from "../../../../api/client";

import type { CombatResponse, MapTokenResponse } from "./token";

const base = (campaignId: string, mapId: string) => `/v1/campaigns/${campaignId}/maps/${mapId}/combat`;

export async function getCombat(campaignId: string, mapId: string): Promise<CombatResponse> {
    return (await api.get<CombatResponse>(base(campaignId, mapId))).data;
}

/** Rolls for each token separately; players may roll once, for their own character. */
export async function rollInitiative(campaignId: string, mapId: string, tokenIds: string[], dice: string): Promise<MapTokenResponse[]> {
    return (await api.post<MapTokenResponse[]>(`${base(campaignId, mapId)}/roll`, { tokenIds, dice })).data;
}

export async function startCombat(campaignId: string, mapId: string): Promise<CombatResponse> {
    return (await api.post<CombatResponse>(`${base(campaignId, mapId)}/start`)).data;
}

/** Ends the turn of turnTokenId; refused if the turn has moved on meanwhile. */
export async function nextTurn(campaignId: string, mapId: string, turnTokenId: string | null): Promise<CombatResponse> {
    return (await api.post<CombatResponse>(`${base(campaignId, mapId)}/next`, { turnTokenId })).data;
}

export async function previousTurn(campaignId: string, mapId: string): Promise<CombatResponse> {
    return (await api.post<CombatResponse>(`${base(campaignId, mapId)}/previous`)).data;
}

/** Also clears everyone's initiative. */
export async function endCombat(campaignId: string, mapId: string): Promise<void> {
    await api.delete(base(campaignId, mapId));
}
