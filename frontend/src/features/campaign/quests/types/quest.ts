import type { Visibility } from "../../types/visibility";

export type QuestStatus = "ACTIVE" | "COMPLETED" | "FAILED";

export const QUEST_STATUS_LABELS: Record<QuestStatus, string> = {
    ACTIVE: "Active",
    COMPLETED: "Completed",
    FAILED: "Failed"
};

export interface QuestResponse {
    id: number;
    campaignId: number;
    title: string;
    status: QuestStatus;
    reward: string | null;
    /** Null when unset, or when the NPC is GM-only and the caller is a player. */
    giverNpcId: number | null;
    giverName: string | null;
    /** Null when unset, or when the location is GM-only and the caller is a player. */
    locationId: number | null;
    locationName: string | null;
    description: string | null;
    /** Always null for players. */
    gmNotes: string | null;
    visibility: Visibility;
    /** Server-computed: the current user is the OWNER or a DM. */
    editable: boolean;
    createdAt: string;
    updatedAt: string;
}

export interface QuestRequest {
    title: string;
    status: QuestStatus;
    reward: string;
    /** Null = no quest giver. */
    giverNpcId: number | null;
    /** Null = no location. */
    locationId: number | null;
    description: string;
    gmNotes: string;
    visibility: Visibility;
}
