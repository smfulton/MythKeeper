import { api } from "../../../../api/client";

import type { DeletedItem, RestoredItem } from "../types/trash";

const base = (campaignId: string) => `/v1/campaigns/${campaignId}/deleted`;

export async function getDeletedItems(campaignId: string): Promise<DeletedItem[]> {
    return (await api.get<DeletedItem[]>(base(campaignId))).data;
}

export async function restoreDeletedItem(campaignId: string, itemId: string): Promise<RestoredItem> {
    return (await api.post<RestoredItem>(`${base(campaignId)}/${itemId}/restore`)).data;
}

export async function purgeDeletedItem(campaignId: string, itemId: string): Promise<void> {
    await api.delete(`${base(campaignId)}/${itemId}`);
}
