import type { CreatureSize } from "../../types/creatureSize";

export type ClaimStatus = "UNCLAIMED" | "PENDING" | "CLAIMED";

export interface PlayerCharacterResponse {
    id: string;
    campaignId: string;
    campaignName: string;
    name: string;
    race: string | null;
    className: string | null;
    level: number;
    /** New tokens start with it. */
    creatureSize: CreatureSize;
    /** The picture's id; null when there is none. See pictures/pictureApi. */
    imageId: string | null;
    description: string | null;
    /** The character in one line, worded by its sheet's template. */
    summary: string | null;
    claimStatus: ClaimStatus;
    /** Null while unclaimed. */
    ownerUsername: string | null;
    ownerDisplayName: string | null;
    claimedAt: string | null;
    /** While unclaimed: the only member who may claim it. */
    reservedForUsername: string | null;
    reservedForDisplayName: string | null;
    /** While PENDING: whose claim waits for the GM. */
    requestedByUsername: string | null;
    requestedByDisplayName: string | null;

    // Server-computed, for the current user.
    editable: boolean;
    claimable: boolean;
    /** Release it, or withdraw their own pending claim. */
    canRelease: boolean;
    canDelete: boolean;

    createdAt: string;
    updatedAt: string;
}

export interface PlayerCharacterRequest {
    name: string;
    race: string;
    className: string;
    level: number;
    creatureSize: CreatureSize;
    description: string;
    /** Creating, GM only: who will play it. Left out: unclaimed. */
    ownerUsername?: string | null;
    /** Creating: the kind of sheet. Left out: Basic. */
    sheetTemplateId?: string;
}

/** How players get characters in a campaign. */
export interface CharacterSettings {
    /** 1 to 20. */
    maxPerPlayer: number;
    claimsLocked: boolean;
    claimsNeedApproval: boolean;
    playersCreate: boolean;
}
