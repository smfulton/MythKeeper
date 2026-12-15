import { api } from "../../../api/client";

import type { PlayerCharacterResponse } from "../../campaign/characters/types/character";

export interface UserResponse {
    id: number;
    username: string;
    displayName: string;
}

/** Dashboard counts. Sessions and quests count only what this user is allowed to see. */
export interface UserSummary {
    campaigns: number;
    characters: number;
    sessions: number;
    activeQuests: number;
}

export async function getCurrentUser(): Promise<UserResponse> {
    const response = await api.get<UserResponse>("/v1/users/me");
    return response.data;
}

export async function getSummary(): Promise<UserSummary> {
    const response = await api.get<UserSummary>("/v1/users/me/summary");
    return response.data;
}

/** My characters across every campaign I still belong to, sorted by name. */
export async function getMyCharacters(): Promise<PlayerCharacterResponse[]> {
    const response = await api.get<PlayerCharacterResponse[]>("/v1/users/me/characters");
    return response.data;
}
