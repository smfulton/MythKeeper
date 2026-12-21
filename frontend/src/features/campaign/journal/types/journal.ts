export interface JournalSessionLink {
    id: string;
    number: number;
    title: string;
}

export interface JournalEntry {
    id: string;
    title: string;
    body: string;
    /** Read by the whole table; otherwise only the author knows of it. */
    shared: boolean;
    author: string;
    /** The reader wrote it, and may change and delete it. */
    mine: boolean;
    /** Null when there is none, or the reader may not see it. */
    session: JournalSessionLink | null;
    createdAt: string;
    updatedAt: string;
}

export interface JournalEntryRequest {
    title: string;
    body: string;
    shared: boolean;
    sessionId: string | null;
}

export type JournalFilter = "all" | "mine" | "table";
