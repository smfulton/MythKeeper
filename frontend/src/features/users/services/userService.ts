import { api } from "../../../api/client";
import type { DiceSkin } from "../../dice/skin";
import type { NextSession, PollToAnswer } from "../../campaign/schedule/types/schedule";

import type { PlayerCharacterResponse } from "../../campaign/characters/types/character";

export interface UserResponse {
    username: string;
    displayName: string;
    /** For emails, which can't ask the browser. Null if it isn't known. */
    timeZone: string | null;
    /** Null while they have the dice everyone starts with. */
    dice: DiceSkin | null;
}

/** Dashboard counts. Sessions and quests count only what this user is allowed to see. */
export interface UserSummary {
    campaigns: number;
    characters: number;
    sessions: number;
    activeQuests: number;
    /** Campaigns where I have no character yet and could claim one. */
    charactersToPick: { campaignId: string; campaignName: string }[];
    /** At most 5, soonest first. */
    nextSessions: NextSession[];
    /** Polls with a date still to come that I haven't answered. */
    pollsToAnswer: PollToAnswer[];
}

export async function getCurrentUser(): Promise<UserResponse> {
    const response = await api.get<UserResponse>("/v1/users/me");
    return response.data;
}

/** Changes the display name and the time zone ("" for none); returns the updated user. */
export async function updateProfile(displayName: string, timeZone: string): Promise<UserResponse> {
    const response = await api.put<UserResponse>("/v1/users/me", { displayName, timeZone });
    return response.data;
}

/** Fails with a 400 if the current password is wrong. */
export async function changePassword(currentPassword: string, newPassword: string): Promise<void> {
    // The refresh cookie goes along so the server keeps this device signed in and signs out the rest.
    await api.put("/v1/users/me/password", { currentPassword, newPassword }, { withCredentials: true });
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

/** One place I am signed in. */
export interface SignedInDevice {
    id: string;
    /** Like "Firefox on Windows"; null when the browser didn't say. */
    name: string | null;
    signedInAt: string;
    /** Renewed every 15 minutes or so while in use. */
    lastSeenAt: string;
    /** The one asking. */
    current: boolean;
}

/** This device first, then the most recently used. The refresh cookie tells the server which is this one. */
export async function getDevices(): Promise<SignedInDevice[]> {
    const response = await api.get<SignedInDevice[]>("/v1/users/me/devices", { withCredentials: true });
    return response.data;
}

export async function signOutDevice(id: string): Promise<void> {
    await api.delete(`/v1/users/me/devices/${id}`);
}

/** Signs out everywhere; keepThis leaves this device signed in. */
export async function signOutEverywhere(keepThis: boolean): Promise<void> {
    await api.delete("/v1/users/me/devices", { params: { keepThis }, withCredentials: true });
}
