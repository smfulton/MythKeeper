import { api } from "../../../../api/client";

import type {
    CharacterSettings,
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

/** Claims an unclaimed character. The result is PENDING when the GM has to approve it. */
export async function claimCharacter(campaignId: number, characterId: number): Promise<PlayerCharacterResponse> {
    const response = await api.post<PlayerCharacterResponse>(`${base(campaignId)}/${characterId}/claim`);
    return response.data;
}

/** Puts a character back for others to claim, or withdraws my pending claim. */
export async function releaseCharacter(campaignId: number, characterId: number): Promise<PlayerCharacterResponse> {
    const response = await api.post<PlayerCharacterResponse>(`${base(campaignId)}/${characterId}/release`);
    return response.data;
}

/** GM: who plays it; null for nobody. */
export async function assignCharacter(
    campaignId: number,
    characterId: number,
    username: string | null
): Promise<PlayerCharacterResponse> {
    const response = await api.put<PlayerCharacterResponse>(`${base(campaignId)}/${characterId}/owner`, { username });
    return response.data;
}

/** GM: the only player who may claim it; null for anyone. */
export async function reserveCharacter(
    campaignId: number,
    characterId: number,
    username: string | null
): Promise<PlayerCharacterResponse> {
    const response = await api.put<PlayerCharacterResponse>(`${base(campaignId)}/${characterId}/reservation`, { username });
    return response.data;
}

/** GM: approves or declines a pending claim. */
export async function answerClaim(
    campaignId: number,
    characterId: number,
    approve: boolean
): Promise<PlayerCharacterResponse> {
    const response = await api.post<PlayerCharacterResponse>(
        `${base(campaignId)}/${characterId}/claim/${approve ? "approve" : "decline"}`
    );
    return response.data;
}

export async function getCharacterSettings(campaignId: number): Promise<CharacterSettings> {
    const response = await api.get<CharacterSettings>(`${base(campaignId)}/settings`);
    return response.data;
}

/** GM only. */
export async function updateCharacterSettings(
    campaignId: number,
    settings: CharacterSettings
): Promise<CharacterSettings> {
    const response = await api.put<CharacterSettings>(`${base(campaignId)}/settings`, settings);
    return response.data;
}

export async function deleteCharacter(
    campaignId: number,
    characterId: number
): Promise<void> {
    await api.delete(`${base(campaignId)}/${characterId}`);
}
