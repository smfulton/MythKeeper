import type { CampaignResponse, CampaignStatus } from "../types/campaign";

export function statusLabel(status: CampaignStatus): string {
    return status === "COMPLETED" ? "Completed" : status === "ARCHIVED" ? "Archived" : "Active";
}

/** Active campaigns first, then completed, then archived; each keeps its order. */
export function byStatus(campaigns: CampaignResponse[]): { active: CampaignResponse[]; putAway: CampaignResponse[] } {
    const rank = (status: CampaignStatus) => (status === "ACTIVE" ? 0 : status === "COMPLETED" ? 1 : 2);
    const putAway = campaigns.filter(campaign => campaign.status !== "ACTIVE")
        .map((campaign, index) => ({ campaign, index }))
        .sort((a, b) => rank(a.campaign.status) - rank(b.campaign.status) || a.index - b.index)
        .map(entry => entry.campaign);
    return { active: campaigns.filter(campaign => campaign.status === "ACTIVE"), putAway };
}
