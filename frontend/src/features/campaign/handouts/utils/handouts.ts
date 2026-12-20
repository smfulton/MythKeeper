import type { HandoutResponse } from "../types/handout";

/** Whether any player has it. Always true for what a player gets. */
export const isShown = (handout: HandoutResponse) => handout.shownAt != null;

/** Who has a handout, in words: for a GM the names, for a player only whether everyone does. */
export function whoHasIt(handout: HandoutResponse): string {
    if (handout.everyone) {
        return "Everyone has it";
    }
    if (handout.shownTo == null) {
        return "Not everyone has it";
    }
    return handout.shownTo.length === 0
        ? "Not shown yet"
        : handout.shownTo.map(reader => reader.displayName ?? reader.username).join(", ");
}

/** How many of a player's handouts they haven't opened yet. */
export const countNew = (handouts: HandoutResponse[], seen: ReadonlySet<string>) =>
    handouts.filter(handout => !seen.has(handout.id)).length;

/** The opened handouts as they were saved in the browser; anything unreadable counts as none. */
export function readSeen(saved: string | null): Set<string> {
    try {
        const ids: unknown = JSON.parse(saved ?? "[]");
        return new Set(Array.isArray(ids) ? ids.filter(id => typeof id === "string") : []);
    } catch {
        return new Set();
    }
}
