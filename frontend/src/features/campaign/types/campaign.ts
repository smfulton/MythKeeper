export type CampaignRole = "OWNER" | "DM" | "PLAYER";

export interface CampaignResponse {
    id: number;
    name: string;
    description: string | null;
    system: string | null;
    ownerUsername: string;
    /** The current user's role in this campaign. */
    role: CampaignRole;
    createdAt: string;
    updatedAt: string;
}

export interface CreateCampaignRequest {
    name: string;
    description: string;
    system: string;
}

export type UpdateCampaignRequest = CreateCampaignRequest;

export interface CampaignMemberResponse {
    username: string;
    displayName: string;
    role: CampaignRole;
    joinedAt: string;
}

export interface CampaignInviteResponse {
    id: number;
    inviteCode: string;
    role: CampaignRole;
    expiresAt: string | null;
    createdAt: string;
}

export interface CreateInviteRequest {
    /** PLAYER or DM (DM invites: owner only). */
    role: Exclude<CampaignRole, "OWNER">;
    /** 1–30 days. */
    expiresInDays: number;
}

/** Owners and DMs can edit the campaign and issue invites. */
export function canManageCampaign(role: CampaignRole): boolean {
    return role === "OWNER" || role === "DM";
}

/** Whether `actor` may remove `target` from the campaign (not counting leaving). */
export function canRemoveMember(actor: CampaignRole, target: CampaignRole): boolean {
    if (target === "OWNER") {
        return false;
    }
    return actor === "OWNER" || (actor === "DM" && target === "PLAYER");
}
