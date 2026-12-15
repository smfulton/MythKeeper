import type { Visibility } from "../../types/visibility";

export type { Visibility };

export interface GameSessionResponse {
    id: number;
    campaignId: number;
    sessionNumber: number;
    title: string;
    /** ISO date (yyyy-mm-dd) or null. */
    playedOn: string | null;
    summary: string | null;
    /** Always null for players. */
    gmNotes: string | null;
    visibility: Visibility;
    createdByUsername: string | null;
    createdByDisplayName: string | null;
    /** Server-computed: the current user is the OWNER or a DM. */
    editable: boolean;
    createdAt: string;
    updatedAt: string;
}

export interface GameSessionRequest {
    /** Null on create means "next number"; on update it keeps the current number. */
    sessionNumber: number | null;
    title: string;
    playedOn: string | null;
    summary: string;
    gmNotes: string;
    visibility: Visibility;
}

/** Formats a yyyy-mm-dd date without the UTC shift that `new Date("yyyy-mm-dd")` causes. */
export function formatPlayedOn(date: string): string {
    const [year, month, day] = date.split("-").map(Number);
    return new Date(year, month - 1, day).toLocaleDateString(undefined, {
        year: "numeric",
        month: "short",
        day: "numeric"
    });
}
