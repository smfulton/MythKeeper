export type CampaignRole = "OWNER" | "DM" | "PLAYER";

/** Anything but ACTIVE is read-only until the owner opens it again. */
export type CampaignStatus = "ACTIVE" | "COMPLETED" | "ARCHIVED";

export interface CampaignResponse {
    id: string;
    name: string;
    description: string | null;
    system: string | null;
    ownerUsername: string;
    /** The current user's role in this campaign. */
    role: CampaignRole;
    /** Whether the live table shows the initiative tracker. */
    initiativeEnabled: boolean;
    status: CampaignStatus;
    /** When it was last completed, archived or opened again. */
    statusChangedAt: string | null;
    /** The ready-made one to look around in. */
    sample: boolean;
    createdAt: string;
    updatedAt: string;
}

export interface CreateCampaignRequest {
    name: string;
    description: string;
    system: string;
}

export interface UpdateCampaignRequest extends CreateCampaignRequest {
    initiativeEnabled?: boolean;
}

export interface CampaignMemberResponse {
    username: string;
    displayName: string;
    role: CampaignRole;
    joinedAt: string;
}

export interface CampaignInviteResponse {
    id: string;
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
