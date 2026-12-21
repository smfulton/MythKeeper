export type DeletedKind = "NPC" | "QUEST" | "LOCATION" | "SESSION";

/** Something deleted in the last 30 days. {@code detail}: what won't come back, or null. */
export interface DeletedItem {
    id: string;
    kind: DeletedKind;
    title: string;
    detail: string | null;
    deletedBy: string | null;
    deletedAt: string;
    keptUntil: string;
}

/** {@code note}: something to know about how it came back, or null. */
export interface RestoredItem {
    id: string;
    kind: DeletedKind;
    title: string;
    note: string | null;
}
