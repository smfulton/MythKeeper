import { api } from "../../../../api/client";

import type { RecentChanges } from "../types/recent";

/** {@code since}: an ISO time, or undefined for since the last live session. */
export async function getRecentChanges(campaignId: string, since?: string): Promise<RecentChanges> {
    return (await api.get<RecentChanges>(`/v1/campaigns/${campaignId}/since-last-session`, { params: since ? { since } : {} })).data;
}
