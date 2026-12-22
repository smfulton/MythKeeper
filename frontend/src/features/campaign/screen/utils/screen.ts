import type { DiceRoll, LiveMessageResponse } from "../../live/types/live";
import { d20Highlight } from "../../live/components/dice/highlight";

/** One roll in big on the table screen. */
export interface ScreenRoll {
    key: string;
    who: string;
    /** What it was for; "" when nobody said. */
    label: string;
    roll: DiceRoll;
    highlight: "crit" | "fumble" | null;
}

/** At most this many rolls show at once. */
export const MAX_ROLLS = 3;

const ROLL_MS = 7_000;
const SPECIAL_MS = 10_000;

/** The rolls in a message, with its other text as their label. */
export function rollsOf(message: LiveMessageResponse): ScreenRoll[] {
    const label = (message.text ?? "").replace(/\[\[.*?]]/g, "…").replace(/\s+/g, " ").trim();
    return (message.rollDetail?.rolls ?? []).map((roll, index) => ({
        key: `${message.id}-${index}`,
        who: message.speakerName ?? message.authorName ?? "Someone",
        label: label === "…" ? "" : label,
        roll,
        highlight: d20Highlight(roll)
    }));
}

/** How long it stays: a natural 20 or 1 deserves a longer look. */
export const rollTime = (roll: ScreenRoll) => roll.highlight ? SPECIAL_MS : ROLL_MS;

/** The newest last; the oldest make room. */
export function addRolls(shown: ScreenRoll[], added: ScreenRoll[]): ScreenRoll[] {
    const known = new Set(shown.map(roll => roll.key));
    return [...shown, ...added.filter(roll => !known.has(roll.key))].slice(-MAX_ROLLS);
}

/** Where the map should be: null for all of it, or a point (fractions of the map) and a zoom (a multiple of "fit"). */
export type ScreenViewpoint = { x: number; y: number; zoom: number } | null;

/** Close enough to see who acts, and still who is around them. */
export const TURN_ZOOM = 1.8;

/** Glides to who acts, but stays as close as the GM's last "look here" was. */
export function viewOfTurn(current: ScreenViewpoint, token: { x: number; y: number }): ScreenViewpoint {
    return { x: token.x, y: token.y, zoom: Math.max(TURN_ZOOM, current?.zoom ?? 1) };
}
