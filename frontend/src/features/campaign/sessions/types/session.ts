import type { LiveMessageResponse } from "../../live/types/live";
import type { Visibility } from "../../types/visibility";

export type { Visibility };

export interface GameSessionResponse {
    id: string;
    campaignId: string;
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
    /** It was played live, so it has a chat log. */
    playedLive: boolean;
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
    /** On update: the texts as the form opened, so notes added live since then are kept. */
    baseSummary?: string;
    baseGmNotes?: string;
}

/** One sitting of a session log entry at the live table. */
export interface LiveSessionPart {
    id: string;
    startedByName: string | null;
    startedAt: string;
    /** Null while running. */
    endedAt: string | null;
}

export interface SessionChatResponse {
    /** Oldest first. */
    liveSessions: LiveSessionPart[];
    /** Only what the current user may read, oldest first. */
    messages: LiveMessageResponse[];
    hasMore: boolean;
}

/** A summary drafted from the entry's /pubnote lines; nothing is saved. */
export interface SessionRecapResponse {
    /** Empty when there are no public notes. */
    draft: string;
    noteCount: number;
    /** The summary saved when the draft was made. */
    currentSummary: string | null;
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
