import { api } from "../../../../api/client";

import type {
    CharacterSettings,
    PlayerCharacterRequest,
    PlayerCharacterResponse
} from "../types/character";

const base = (campaignId: string) => `/v1/campaigns/${campaignId}/characters`;

export async function getCharacters(
    campaignId: string
): Promise<PlayerCharacterResponse[]> {
    const response = await api.get<PlayerCharacterResponse[]>(base(campaignId));
    return response.data;
}

export async function createCharacter(
    campaignId: string,
    request: PlayerCharacterRequest
): Promise<PlayerCharacterResponse> {
    const response = await api.post<PlayerCharacterResponse>(base(campaignId), request);
    return response.data;
}

export async function updateCharacter(
    campaignId: string,
    characterId: string,
    request: PlayerCharacterRequest
): Promise<PlayerCharacterResponse> {
    const response = await api.put<PlayerCharacterResponse>(
        `${base(campaignId)}/${characterId}`,
        request
    );
    return response.data;
}

/** Claims an unclaimed character. The result is PENDING when the GM has to approve it. */
export async function claimCharacter(campaignId: string, characterId: string): Promise<PlayerCharacterResponse> {
    const response = await api.post<PlayerCharacterResponse>(`${base(campaignId)}/${characterId}/claim`);
    return response.data;
}

/** Puts a character back for others to claim, or withdraws my pending claim. */
export async function releaseCharacter(campaignId: string, characterId: string): Promise<PlayerCharacterResponse> {
    const response = await api.post<PlayerCharacterResponse>(`${base(campaignId)}/${characterId}/release`);
    return response.data;
}

/** GM: who plays it; null for nobody. */
export async function assignCharacter(
    campaignId: string,
    characterId: string,
    username: string | null
): Promise<PlayerCharacterResponse> {
    const response = await api.put<PlayerCharacterResponse>(`${base(campaignId)}/${characterId}/owner`, { username });
    return response.data;
}

/** GM: the only player who may claim it; null for anyone. */
export async function reserveCharacter(
    campaignId: string,
    characterId: string,
    username: string | null
): Promise<PlayerCharacterResponse> {
    const response = await api.put<PlayerCharacterResponse>(`${base(campaignId)}/${characterId}/reservation`, { username });
    return response.data;
}

/** GM: approves or declines a pending claim. */
export async function answerClaim(
    campaignId: string,
    characterId: string,
    approve: boolean
): Promise<PlayerCharacterResponse> {
    const response = await api.post<PlayerCharacterResponse>(
        `${base(campaignId)}/${characterId}/claim/${approve ? "approve" : "decline"}`
    );
    return response.data;
}

export async function getCharacterSettings(campaignId: string): Promise<CharacterSettings> {
    const response = await api.get<CharacterSettings>(`${base(campaignId)}/settings`);
    return response.data;
}

/** GM only. */
export async function updateCharacterSettings(
    campaignId: string,
    settings: CharacterSettings
): Promise<CharacterSettings> {
    const response = await api.put<CharacterSettings>(`${base(campaignId)}/settings`, settings);
    return response.data;
}

export async function deleteCharacter(
    campaignId: string,
    characterId: string
): Promise<void> {
    await api.delete(`${base(campaignId)}/${characterId}`);
}
