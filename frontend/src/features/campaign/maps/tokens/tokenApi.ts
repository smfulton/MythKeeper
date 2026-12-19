import { api } from "../../../../api/client";

import type { AddTokensRequest, MapTokenResponse, TokenMove, UpdateTokenRequest } from "./token";

const base = (campaignId: string, mapId: string) => `/v1/campaigns/${campaignId}/maps/${mapId}/tokens`;

export async function getTokens(campaignId: string, mapId: string): Promise<MapTokenResponse[]> {
    return (await api.get<MapTokenResponse[]>(base(campaignId, mapId))).data;
}

export async function addTokens(campaignId: string, mapId: string, request: AddTokensRequest): Promise<MapTokenResponse[]> {
    return (await api.post<MapTokenResponse[]>(base(campaignId, mapId), request)).data;
}

export async function moveTokens(campaignId: string, mapId: string, moves: TokenMove[]): Promise<MapTokenResponse[]> {
    return (await api.put<MapTokenResponse[]>(`${base(campaignId, mapId)}/positions`, { moves })).data;
}

export async function updateToken(
    campaignId: string,
    mapId: string,
    tokenId: string,
    request: UpdateTokenRequest
): Promise<MapTokenResponse> {
    return (await api.patch<MapTokenResponse>(`${base(campaignId, mapId)}/${tokenId}`, request)).data;
}

export async function removeToken(campaignId: string, mapId: string, tokenId: string): Promise<void> {
    await api.delete(`${base(campaignId, mapId)}/${tokenId}`);
}

export async function clearTokens(campaignId: string, mapId: string): Promise<void> {
    await api.delete(base(campaignId, mapId));
}

/** The GM's undo of a removal: puts the token back with its number. */
export async function restoreToken(campaignId: string, mapId: string, token: MapTokenResponse): Promise<MapTokenResponse> {
    const response = await api.post<MapTokenResponse>(`${base(campaignId, mapId)}/restore`, {
        kind: token.kind,
        number: token.number,
        characterId: token.characterId,
        npcId: token.npcId,
        name: token.kind === "ENEMY" ? token.name : null,
        x: token.x,
        y: token.y,
        creatureSize: token.creatureSize,
        size: token.size,
        normalSize: token.kind === "ENEMY" ? token.normalSize : null,
        rotation: token.rotation,
        hidden: token.hidden,
        locked: token.locked,
        hp: token.hp,
        maxHp: token.maxHp,
        conditions: token.conditions,
        initiative: token.initiative,
        imageId: token.kind === "ENEMY" ? token.imageId : null
    });
    return response.data;
}
