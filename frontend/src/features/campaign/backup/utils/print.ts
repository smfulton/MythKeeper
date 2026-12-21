import type { GameSessionResponse } from "../../sessions/types/session";

export type PrintSection = "sessions" | "quests" | "npcs" | "places";

export const PRINT_SECTIONS: { value: PrintSection; label: string }[] = [
    { value: "sessions", label: "Session log" },
    { value: "quests", label: "Quests" },
    { value: "npcs", label: "NPCs" },
    { value: "places", label: "Places" }
];

/** Oldest first, as a story is read. */
export function inPlayOrder(sessions: GameSessionResponse[]): GameSessionResponse[] {
    return [...sessions].sort((a, b) => a.sessionNumber - b.sessionNumber);
}

/** "Greyvale › The Mill": a place with the places it is inside, outermost first. */
export function placePath(id: string, places: { id: string; name: string; parentId: string | null }[]): string {
    const byId = new Map(places.map(place => [place.id, place]));
    const names: string[] = [];
    const seen = new Set<string>();
    for (let at = byId.get(id); at && !seen.has(at.id); at = at.parentId ? byId.get(at.parentId) : undefined) {
        seen.add(at.id);
        names.unshift(at.name);
    }
    return names.join(" › ");
}

/** "Played 20 Nov 2026", from a yyyy-mm-dd date, read as that day wherever the reader is. */
export function playedOnText(date: string | null): string | null {
    if (!date) {
        return null;
    }
    const [year, month, day] = date.split("-").map(Number);
    return `Played ${new Date(year, month - 1, day).toLocaleDateString(undefined, { dateStyle: "medium" })}`;
}
