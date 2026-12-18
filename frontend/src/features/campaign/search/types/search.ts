import type { Visibility } from "../../types/visibility";

export type SearchResultKind = "SESSION" | "QUEST" | "NPC" | "LOCATION" | "CHARACTER";

export interface SearchResult {
    kind: SearchResultKind;
    id: string;
    title: string;
    /** Session date (ISO), quest status, NPC title, location type, or character level/race/class. */
    detail: string | null;
    /** Text around the match, or null when only the title matched. */
    snippet: string | null;
    visibility: Visibility;
}

/** Shortest query the server accepts. */
export const MIN_SEARCH_LENGTH = 2;

export const SEARCH_KIND_LABELS: Record<SearchResultKind, string> = {
    SESSION: "Session",
    QUEST: "Quest",
    NPC: "NPC",
    LOCATION: "Location",
    CHARACTER: "Character"
};

/** The DOM id of a result's card in the workspace, used to scroll to it. */
export function searchTargetId(kind: SearchResultKind, id: string): string {
    return `${kind.toLowerCase()}-${id}`;
}
