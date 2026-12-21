import type { RecentChange, RecentChangeKind, RecentRange } from "../types/recent";

const DAY = 24 * 60 * 60 * 1000;

/** The time to ask for: undefined lets the server use the last live session. */
export function sinceFor(range: RecentRange, now: Date): string | undefined {
    return range === "session" ? undefined : new Date(now.getTime() - (range === "week" ? 7 : 30) * DAY).toISOString();
}

const GROUPS: { kinds: RecentChangeKind[]; label: string }[] = [
    { kinds: ["SESSION"], label: "Session log" },
    { kinds: ["QUEST"], label: "Quests" },
    { kinds: ["NPC"], label: "NPCs" },
    { kinds: ["LOCATION"], label: "Places" },
    { kinds: ["HANDOUT"], label: "Handouts you were given" },
    { kinds: ["LOOT", "AWARD"], label: "Loot and advancement" },
    { kinds: ["JOURNAL"], label: "Shared journal entries" }
];

/** Grouped by what they are, in a fixed order; empty groups left out. Each keeps newest first. */
export function groupChanges(changes: RecentChange[]): { label: string; changes: RecentChange[] }[] {
    return GROUPS
        .map(group => ({ label: group.label, changes: changes.filter(change => group.kinds.includes(change.kind)) }))
        .filter(group => group.changes.length > 0);
}

const QUEST_STATUS: Record<string, string> = { ACTIVE: "active", COMPLETED: "completed", FAILED: "failed" };

/** The small text after a title. */
export function changeDetail(change: RecentChange): string | null {
    switch (change.kind) {
        case "QUEST":
            return change.detail ? QUEST_STATUS[change.detail] ?? change.detail.toLowerCase() : null;
        case "LOCATION":
            return change.detail ? change.detail.charAt(0) + change.detail.slice(1).toLowerCase() : null;
        case "JOURNAL":
            return change.detail ? `by ${change.detail}` : null;
        default:
            return change.detail;
    }
}

/** Opened like a search result. */
export function canOpen(change: RecentChange): change is RecentChange & { id: string; kind: "SESSION" | "QUEST" | "NPC" | "LOCATION" } {
    return change.id !== null && ["SESSION", "QUEST", "NPC", "LOCATION"].includes(change.kind);
}
