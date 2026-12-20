import { api } from "../../../../api/client";

import type { SafetyKind, SafetyTopic } from "../types/safety";

const base = (campaignId: string) => `/v1/campaigns/${campaignId}/safety`;
const xCard = (campaignId: string) => `/v1/campaigns/${campaignId}/live/x-card`;

/** Lines first, then by the alphabet. */
export async function getSafetyTopics(campaignId: string): Promise<SafetyTopic[]> {
    return (await api.get<SafetyTopic[]>(base(campaignId))).data;
}

/** Any member may add one. Nobody can find out who did. */
export async function addSafetyTopic(campaignId: string, kind: SafetyKind, text: string): Promise<void> {
    await api.post(base(campaignId), { kind, text });
}

/** GM only. */
export async function updateSafetyTopic(campaignId: string, id: string, kind: SafetyKind, text: string): Promise<void> {
    await api.put(`${base(campaignId)}/${id}`, { kind, text });
}

/** GM only. */
export async function deleteSafetyTopic(campaignId: string, id: string): Promise<void> {
    await api.delete(`${base(campaignId)}/${id}`);
}

/** Tells the GMs that someone tapped the X-card, not who. */
export async function tapXCard(campaignId: string): Promise<void> {
    await api.post(xCard(campaignId));
}

/** GM: this tap was seen; it isn't shown again after a reload. */
export async function closeXCard(campaignId: string, tapId: string): Promise<void> {
    await api.delete(`${xCard(campaignId)}/${tapId}`);
}
