import { api } from "../../../../api/client";
import type { CampaignResponse } from "../../types/campaign";

/** The campaign as a JSON file (OWNER/DM). */
export async function exportCampaign(campaignId: string): Promise<Blob> {
    return (await api.get<Blob>(`/v1/campaigns/${campaignId}/export`, { responseType: "blob" })).data;
}

/** A new campaign of mine from a file read with readBackupFile. */
export async function importCampaign(backup: unknown): Promise<CampaignResponse> {
    return (await api.post<CampaignResponse>("/v1/campaigns/import", backup)).data;
}
