export interface PlayerCharacterResponse {
    id: number;
    campaignId: number;
    campaignName: string;
    name: string;
    race: string | null;
    className: string | null;
    level: number;
    description: string | null;
    ownerUsername: string;
    ownerDisplayName: string;
    /** Server-computed: the current user may edit or delete this character. */
    editable: boolean;
    createdAt: string;
    updatedAt: string;
}

export interface PlayerCharacterRequest {
    name: string;
    race: string;
    className: string;
    level: number;
    description: string;
}
