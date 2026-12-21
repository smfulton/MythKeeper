import type { DeletedKind } from "../types/trash";

const KINDS: Record<DeletedKind, string> = {
    NPC: "NPC",
    QUEST: "Quest",
    LOCATION: "Location",
    SESSION: "Session"
};

export function kindLabel(kind: DeletedKind): string {
    return KINDS[kind] ?? kind;
}

/** "Gone in 30 days" (just deleted), "Gone in 2 days", "Gone within a day". */
export function goneIn(keptUntil: string, now: Date): string {
    const days = Math.ceil((new Date(keptUntil).getTime() - now.getTime()) / 86_400_000);
    return days <= 1 ? "Gone within a day" : `Gone in ${days} days`;
}

/** Said when something is deleted: it isn't gone yet. */
export const RECOVERABLE = "You can bring it back from Recently deleted for 30 days.";
