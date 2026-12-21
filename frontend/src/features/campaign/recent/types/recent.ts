export type RecentChangeKind = "SESSION" | "QUEST" | "NPC" | "LOCATION" | "HANDOUT" | "LOOT" | "AWARD" | "JOURNAL";

export interface RecentChange {
    kind: RecentChangeKind;
    /** Where it can be opened; null for loot and awards. */
    id: string | null;
    title: string;
    detail: string | null;
    /** Made since, not only changed. */
    isNew: boolean;
    at: string;
}

export interface RecentChanges {
    since: string;
    /** The session log entry of the live session that ended then; null for a chosen time or when none has ended. */
    lastSession: { id: string; number: number | null; title: string } | null;
    /** Newest first. */
    changes: RecentChange[];
    /** There were more than were sent. */
    more: boolean;
}

/** Since the last live session, or the last 7 or 30 days. */
export type RecentRange = "session" | "week" | "month";
