import { api } from "../../../../api/client";

import type { SearchResult } from "../types/search";

/** Up to 30 results, best first. Players never get GM-only items or GM notes. */
export async function searchCampaign(campaignId: number, query: string): Promise<SearchResult[]> {
    const response = await api.get<SearchResult[]>(`/v1/campaigns/${campaignId}/search`, {
        params: { q: query }
    });
    return response.data;
}
