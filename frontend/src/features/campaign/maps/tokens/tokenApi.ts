import { api } from "../../../../api/client";

import type { AddTokensRequest, BulkTokenRequest, MapTokenResponse, TokenMove, UpdateTokenGroupRequest, UpdateTokenRequest } from "./token";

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
        imageId: token.kind === "ENEMY" ? token.imageId : null,
        groupId: token.kind === "ENEMY" ? token.groupId : null,
        playerName: token.kind === "ENEMY" ? token.playerName : null
    });
    return response.data;
}

const groups = (campaignId: string, mapId: string) => `/v1/campaigns/${campaignId}/maps/${mapId}/token-groups`;

/** GM: puts enemy tokens in a new group; they leave the ones they were in. */
export async function groupTokens(campaignId: string, mapId: string, tokenIds: string[]): Promise<MapTokenResponse[]> {
    const response = await api.post<MapTokenResponse[]>(groups(campaignId, mapId), { tokenIds });
    return response.data;
}

/** GM: renames a group, or hides or locks every token in it. */
export async function updateTokenGroup(
    campaignId: string, mapId: string, groupId: string, request: UpdateTokenGroupRequest
): Promise<MapTokenResponse[]> {
    const response = await api.patch<MapTokenResponse[]>(`${groups(campaignId, mapId)}/${groupId}`, request);
    return response.data;
}

/** GM: takes a group apart; its tokens stay. */
export async function ungroupTokens(campaignId: string, mapId: string, groupId: string): Promise<MapTokenResponse[]> {
    const response = await api.delete<MapTokenResponse[]>(`${groups(campaignId, mapId)}/${groupId}`);
    return response.data;
}

/** GM: damage, healing or conditions for many tokens; gives back those that changed. */
export async function bulkTokens(campaignId: string, mapId: string, request: BulkTokenRequest): Promise<MapTokenResponse[]> {
    const response = await api.post<MapTokenResponse[]>(`${base(campaignId, mapId)}/bulk`, request);
    return response.data;
}
