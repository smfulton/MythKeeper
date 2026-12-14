import { api } from "../../../../api/client";

import type {
    PlayerCharacterRequest,
    PlayerCharacterResponse
} from "../types/character";

const base = (campaignId: number) => `/v1/campaigns/${campaignId}/characters`;

export async function getCharacters(
    campaignId: number
): Promise<PlayerCharacterResponse[]> {
    const response = await api.get<PlayerCharacterResponse[]>(base(campaignId));
    return response.data;
}

export async function createCharacter(
    campaignId: number,
    request: PlayerCharacterRequest
): Promise<PlayerCharacterResponse> {
    const response = await api.post<PlayerCharacterResponse>(base(campaignId), request);
    return response.data;
}

export async function updateCharacter(
    campaignId: number,
    characterId: number,
    request: PlayerCharacterRequest
): Promise<PlayerCharacterResponse> {
    const response = await api.put<PlayerCharacterResponse>(
        `${base(campaignId)}/${characterId}`,
        request
    );
    return response.data;
}

export async function deleteCharacter(
    campaignId: number,
    characterId: number
): Promise<void> {
    await api.delete(`${base(campaignId)}/${characterId}`);
}
