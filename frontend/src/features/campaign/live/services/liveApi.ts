import { api } from "../../../../api/client";

import type { LiveMessageResponse, LiveSessionResponse, LiveStateResponse, SpeakAs, SpeakerOption } from "../types/live";

const base = (campaignId: number) => `/v1/campaigns/${campaignId}/live`;

export async function getLiveState(campaignId: number): Promise<LiveStateResponse> {
    const response = await api.get<LiveStateResponse>(base(campaignId));
    return response.data;
}

/** Continues the given session log entry, or creates the next one when gameSessionId is null. */
export async function startLiveSession(
    campaignId: number,
    gameSessionId: number | null,
    title?: string
): Promise<LiveStateResponse> {
    const response = await api.post<LiveStateResponse>(base(campaignId), { gameSessionId, title: title ?? null });
    return response.data;
}

export async function endLiveSession(campaignId: number): Promise<void> {
    await api.post(`${base(campaignId)}/end`);
}

export async function postLiveMessage(
    campaignId: number,
    text: string,
    speakAs?: SpeakAs | null
): Promise<LiveMessageResponse> {
    const response = await api.post<LiveMessageResponse>(`${base(campaignId)}/messages`, { text, speakAs: speakAs ?? null });
    return response.data;
}

/** Who the current user may speak as: themself, their characters, and (GM) every NPC. */
export async function getSpeakers(campaignId: number): Promise<SpeakerOption[]> {
    const response = await api.get<SpeakerOption[]>(`${base(campaignId)}/speakers`);
    return response.data;
}

/** GM: show a map to the table, or put it away with null. */
export async function showMap(campaignId: number, mapId: number | null): Promise<LiveSessionResponse> {
    const response = await api.put<LiveSessionResponse>(`/v1/campaigns/${campaignId}/live/map`, { mapId });
    return response.data;
}

/** Pings a point (fractions 0..1) on a map. Answered with 429 when too often. */
export async function ping(campaignId: number, mapId: number, x: number, y: number): Promise<void> {
    await api.post(`/v1/campaigns/${campaignId}/live/ping`, { mapId, x, y });
}

/** GM: moves everyone's view of the shown map to this point and zoom (a multiple of "fit"). */
export async function shareView(campaignId: number, mapId: number, x: number, y: number, zoom: number): Promise<void> {
    await api.post(`/v1/campaigns/${campaignId}/live/view`, { mapId, x, y, zoom });
}
