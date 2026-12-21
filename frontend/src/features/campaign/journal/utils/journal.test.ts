import { describe, expect, it } from "vitest";

import type { JournalEntry } from "../types/journal";
import { filterEntries, preview, upsert } from "./journal";

const entry = (id: string, mine: boolean, createdAt: string): JournalEntry =>
    ({ id, title: id, body: "", shared: !mine, author: mine ? "me" : "them", mine, session: null, createdAt, updatedAt: createdAt });

describe("journal", () => {
    const entries = [entry("b", false, "2026-12-02T00:00:00Z"), entry("a", true, "2026-12-01T00:00:00Z")];

    it("filters mine and the table's", () => {
        expect(filterEntries(entries, "all").map(e => e.id)).toEqual(["b", "a"]);
        expect(filterEntries(entries, "mine").map(e => e.id)).toEqual(["a"]);
        expect(filterEntries(entries, "table").map(e => e.id)).toEqual(["b"]);
    });

    it("folds long text at a word", () => {
        expect(preview("short")).toEqual({ text: "short", cut: false });
        const long = "word ".repeat(100);
        const folded = preview(long, 22);
        expect(folded.cut).toBe(true);
        expect(folded.text).toBe("word word word word…");
    });

    it("keeps newest first when adding or editing", () => {
        const added = upsert(entries, entry("c", true, "2026-12-03T00:00:00Z"));
        expect(added.map(e => e.id)).toEqual(["c", "b", "a"]);
        const edited = upsert(added, { ...entries[1], title: "changed" });
        expect(edited.map(e => e.title)).toEqual(["c", "b", "changed"]);
    });
});
