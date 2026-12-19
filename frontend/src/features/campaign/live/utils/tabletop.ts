import type { MapTokenResponse, TokenMove } from "../../maps/tokens/token";
import type { MapGrid } from "../../maps/types/map";
import type { LiveMessageResponse } from "../types/live";
import { snapCentre, type MapSize } from "./grid";

/** Adds messages, skipping ones already shown (a message can arrive both from the POST and the socket). Oldest first. */
export function mergeMessages(existing: LiveMessageResponse[], incoming: LiveMessageResponse[]): LiveMessageResponse[] {
    const byId = new Map(existing.map(message => [message.id, message]));
    for (const message of incoming) {
        byId.set(message.id, message);
    }
    return [...byId.values()].sort((a, b) => a.createdAt < b.createdAt ? -1 : a.createdAt > b.createdAt ? 1 : 0);
}

const KIND_ORDER = { PC: 0, NPC: 1, ENEMY: 2 } as const;

/** Adds or replaces tokens; an older copy (lower version) never overwrites a newer one. Sorted P, N, E. */
export function upsertTokens(existing: MapTokenResponse[], incoming: MapTokenResponse[]): MapTokenResponse[] {
    const byId = new Map(existing.map(token => [token.id, token]));
    for (const token of incoming) {
        const current = byId.get(token.id);
        if (!current || token.version >= current.version) {
            byId.set(token.id, token);
        }
    }
    return [...byId.values()].sort((a, b) => KIND_ORDER[a.kind] - KIND_ORDER[b.kind] || a.number - b.number);
}

/**
 * Tokens that were moved. Only their place is news: HP or conditions may have changed on a sheet at the
 * same moment, and then the copy that comes with the move still has the old ones.
 */
export function placeTokens(existing: MapTokenResponse[], moved: MapTokenResponse[]): MapTokenResponse[] {
    const byId = new Map(existing.map(token => [token.id, token]));
    return upsertTokens(existing, moved.map(token => {
        const current = byId.get(token.id);
        return current ? { ...current, x: token.x, y: token.y, version: token.version } : token;
    }));
}

/** A rectangle in fractions of the map (0..1), x1 ≤ x2 and y1 ≤ y2. */
export interface MapBox {
    x1: number;
    y1: number;
    x2: number;
    y2: number;
}

/** The ids of the tokens whose centre is inside the box. */
export function tokensInBox(tokens: MapTokenResponse[], box: MapBox): string[] {
    return tokens
        .filter(token => token.x >= box.x1 && token.x <= box.x2 && token.y >= box.y1 && token.y <= box.y2)
        .map(token => token.id);
}

/** Click selects one; Shift-click adds or takes away. */
export function toggleSelection(current: Set<string>, tokenId: string, additive: boolean): Set<string> {
    if (!additive) {
        return new Set([tokenId]);
    }
    const next = new Set(current);
    if (next.has(tokenId)) {
        next.delete(tokenId);
    } else {
        next.add(tokenId);
    }
    return next;
}

const clamp = (value: number) => Math.min(1, Math.max(0, value));

/** Arrow-key moves for the tokens: a small step, or a big one with Shift. Kept on the map. */
export function nudge(tokens: MapTokenResponse[], key: string, big: boolean): TokenMove[] {
    const step = big ? 0.025 : 0.005;
    const dx = key === "arrowleft" ? -step : key === "arrowright" ? step : 0;
    const dy = key === "arrowup" ? -step : key === "arrowdown" ? step : 0;
    return tokens.map(token => ({ id: token.id, x: clamp(token.x + dx), y: clamp(token.y + dy), version: token.version }));
}

/** Arrow-key moves on a snapping grid: one square, or five with Shift. */
export function nudgeOnGrid(tokens: MapTokenResponse[], key: string, big: boolean, grid: MapGrid, map: MapSize): TokenMove[] {
    const step = grid.cell * (big ? 5 : 1);
    const dx = key === "arrowleft" ? -step : key === "arrowright" ? step : 0;
    const dy = key === "arrowup" ? -step : key === "arrowdown" ? step : 0;
    return tokens.map(token => ({
        id: token.id,
        ...snapCentre({ x: clamp(token.x + dx / map.width), y: clamp(token.y + dy / map.height) }, token.size, grid, map),
        version: token.version
    }));
}

/** Tab / Shift+Tab: the next (or previous) token after the last selected one, wrapping round. */
export function nextTokenId(tokens: MapTokenResponse[], lastSelectedId: string | null, backwards: boolean): string | null {
    if (tokens.length === 0) {
        return null;
    }
    const index = lastSelectedId == null ? -1 : tokens.findIndex(token => token.id === lastSelectedId);
    const step = backwards ? -1 : 1;
    const start = index === -1 && backwards ? 0 : index;
    return tokens[(start + step + tokens.length) % tokens.length].id;
}

/** "Goblin 3" is one of the Goblins. */
export function enemyGroup(name: string): string {
    return name.replace(/\s+\d+$/, "");
}

/** The other enemies of the same name, whatever their number: those added together with it. */
export function enemiesLike(token: MapTokenResponse, tokens: MapTokenResponse[]): MapTokenResponse[] {
    return token.kind !== "ENEMY" ? [] : tokens.filter(other =>
        other.kind === "ENEMY" && other.id !== token.id && enemyGroup(other.name) === enemyGroup(token.name));
}

/** A steady colour per person, so a table can tell whose ping is whose. */
export const PING_COLORS = ["#f59e0b", "#22c55e", "#3b82f6", "#ec4899", "#a855f7", "#14b8a6", "#f97316", "#eab308"];

export function pingColor(username: string): string {
    let hash = 0;
    for (const char of username) {
        hash = (hash * 31 + char.charCodeAt(0)) | 0;
    }
    return PING_COLORS[Math.abs(hash) % PING_COLORS.length];
}
