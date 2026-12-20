import { api } from "../../../../api/client";

import type { Picture } from "../../pictures/picture";
import type { HandoutDraft, HandoutResponse } from "../types/handout";

const base = (campaignId: string) => `/v1/campaigns/${campaignId}/handouts`;

/** Newest first. Players get only those they were shown. */
export async function getHandouts(campaignId: string): Promise<HandoutResponse[]> {
    return (await api.get<HandoutResponse[]>(base(campaignId))).data;
}

/** Adds a handout, or changes the one with the given id. */
export async function saveHandout(campaignId: string, id: string | null, draft: HandoutDraft): Promise<HandoutResponse> {
    const form = new FormData();
    form.append("title", draft.title);
    form.append("body", draft.body);
    if (draft.picture) {
        form.append("file", draft.picture, "picture");
    }
    // The browser adds the boundary itself; see uploadMap.
    const config = { headers: { "Content-Type": "multipart/form-data" } };
    if (id == null) {
        return (await api.post<HandoutResponse>(base(campaignId), form, config)).data;
    }
    form.append("removeImage", String(draft.removePicture));
    return (await api.put<HandoutResponse>(`${base(campaignId)}/${id}`, form, config)).data;
}

/** Who has it from now on: everyone, or exactly these players. It opens for those who are new. */
export async function showHandout(campaignId: string, id: string, everyone: boolean, usernames: string[]): Promise<HandoutResponse> {
    return (await api.put<HandoutResponse>(`${base(campaignId)}/${id}/readers`, { everyone, usernames })).data;
}

/** Opens it again for everyone who has it. */
export async function showHandoutAgain(campaignId: string, id: string): Promise<void> {
    await api.post(`${base(campaignId)}/${id}/show-again`);
}

export async function deleteHandout(campaignId: string, id: string): Promise<void> {
    await api.delete(`${base(campaignId)}/${id}`);
}

export const handoutPicture = (handout: HandoutResponse): Picture | null =>
    handout.imageId == null ? null : { id: handout.imageId, path: `${base(handout.campaignId)}/${handout.id}/image/${handout.imageId}` };
