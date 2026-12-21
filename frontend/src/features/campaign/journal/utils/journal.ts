import type { JournalEntry, JournalFilter } from "../types/journal";

/** "all": everything the reader may read; "mine": their own, private or shared; "table": others' shared ones. */
export function filterEntries(entries: JournalEntry[], filter: JournalFilter): JournalEntry[] {
    return filter === "mine" ? entries.filter(entry => entry.mine)
        : filter === "table" ? entries.filter(entry => !entry.mine)
        : entries;
}

/** Long entries start folded: the first lines, cut at a word. */
export function preview(body: string, max = 280): { text: string; cut: boolean } {
    if (body.length <= max) {
        return { text: body, cut: false };
    }
    const space = body.lastIndexOf(" ", max);
    return { text: `${body.slice(0, space > max / 2 ? space : max).trimEnd()}…`, cut: true };
}

/** Puts an edited or new entry where the server would: newest first by when it was written. */
export function upsert(entries: JournalEntry[], entry: JournalEntry): JournalEntry[] {
    const rest = entries.filter(other => other.id !== entry.id);
    return [...rest, entry].sort((a, b) => b.createdAt.localeCompare(a.createdAt));
}
