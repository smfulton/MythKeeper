import type { Visibility } from "../../types/visibility";

export type NpcStatus = "ALIVE" | "DEAD" | "UNKNOWN";

export const NPC_STATUS_LABELS: Record<NpcStatus, string> = {
    ALIVE: "Alive",
    DEAD: "Dead",
    UNKNOWN: "Unknown"
};

export interface NpcResponse {
    id: number;
    campaignId: number;
    name: string;
    title: string | null;
    status: NpcStatus;
    /** Null when unset, or when the location is GM-only and the caller is a player. */
    locationId: number | null;
    locationName: string | null;
    description: string | null;
    /** Always null for players. */
    gmNotes: string | null;
    visibility: Visibility;
    createdByUsername: string | null;
    /** Server-computed: the current user is the OWNER or a DM. */
    editable: boolean;
    createdAt: string;
    updatedAt: string;
}

export interface NpcRequest {
    name: string;
    title: string;
    status: NpcStatus;
    /** Null = no location. */
    locationId: number | null;
    description: string;
    gmNotes: string;
    visibility: Visibility;
}
