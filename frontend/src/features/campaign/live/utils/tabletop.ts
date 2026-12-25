import type { MapTokenResponse, TokenMove } from "../../maps/tokens/token";
import type { MapGrid } from "../../maps/types/map";
import { NPC_STATUS_LABELS, type NpcResponse } from "../../npcs/types/npc";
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

/**
 * What a token's nameplate says: a player character's name ("Nyx"; its token already says P1), or the
 * code and name of the rest ("E1 · Darkling", without the number that repeats the code).
 */
export function plateText(token: MapTokenResponse): string {
    if (token.kind === "PC") {
        return token.name;
    }
    return `${token.code} · ${token.kind === "ENEMY" ? enemyGroup(token.name) : token.name}`;
}

/** "Nyx Vale" → "NV": what a character's token shows without a picture, its name being on the pill. */
export function initials(name: string): string {
    return name.split(/\s+/).filter(Boolean).slice(0, 2).map(word => word[0].toUpperCase()).join("");
}

/** An enemy group, or an enemy in none, in the order the first of each comes. */
export type EnemyEntry =
    | { kind: "group"; id: string; name: string; tokens: MapTokenResponse[] }
    | { kind: "token"; token: MapTokenResponse };

export function enemyEntries(enemies: MapTokenResponse[]): EnemyEntry[] {
    const entries: EnemyEntry[] = [];
    const groups = new Map<string, MapTokenResponse[]>();
    for (const token of enemies) {
        if (token.groupId == null) {
            entries.push({ kind: "token", token });
        } else if (groups.has(token.groupId)) {
            groups.get(token.groupId)!.push(token);
        } else {
            const tokens = [token];
            groups.set(token.groupId, tokens);
            entries.push({ kind: "group", id: token.groupId, name: token.groupName ?? enemyGroup(token.name), tokens });
        }
    }
    return entries;
}

/** Tokens that aren't down; one without HP counts as up. */
export function aliveCount(tokens: MapTokenResponse[]): number {
    return tokens.filter(token => token.health !== "DOWN").length;
}

/** The group's HP added up, counting none below 0; null when no token has HP. */
export function groupHp(tokens: MapTokenResponse[]): { hp: number; maxHp: number } | null {
    const counted = tokens.filter(token => token.hp != null && token.maxHp != null);
    if (counted.length === 0) {
        return null;
    }
    return counted.reduce((sum, token) => ({ hp: sum.hp + Math.max(0, token.hp!), maxHp: sum.maxHp + token.maxHp! }), { hp: 0, maxHp: 0 });
}

export type EnemySort = "number" | "name" | "hp" | "initiative";

/** Enemies in the panel's order: by number, name, lowest HP first (those without at the end) or initiative. */
export function sortEnemies(enemies: MapTokenResponse[], sort: EnemySort): MapTokenResponse[] {
    const byNumber = (a: MapTokenResponse, b: MapTokenResponse) => a.number - b.number;
    const list = [...enemies];
    switch (sort) {
        case "name":
            return list.sort((a, b) => a.name.localeCompare(b.name, undefined, { numeric: true }) || byNumber(a, b));
        case "hp":
            return list.sort((a, b) => (a.hp ?? Infinity) - (b.hp ?? Infinity) || byNumber(a, b));
        case "initiative":
            return list.sort((a, b) => (b.initiative ?? -Infinity) - (a.initiative ?? -Infinity) || byNumber(a, b));
        default:
            return list.sort(byNumber);
    }
}

/** The panel's search: code, name, the name players see, group, conditions, or bloodied, down, hidden. */
export function matchesSearch(token: MapTokenResponse, query: string): boolean {
    const wanted = query.trim().toLowerCase();
    if (!wanted) {
        return true;
    }
    const words = [
        token.code, token.name, token.playerName, token.groupName, ...token.conditions,
        token.health === "BLOODIED" ? "bloodied" : null, token.health === "DOWN" ? "down" : null, token.hidden ? "hidden" : null
    ];
    return words.some(word => word != null && word.toLowerCase().includes(wanted));
}

/** The panel's search for NPCs, on the map or not: every word in the name, title, location, status or its token. */
export function matchesNpc(npc: NpcResponse, token: MapTokenResponse | undefined, query: string): boolean {
    const texts = [npc.name, npc.title, npc.locationName, NPC_STATUS_LABELS[npc.status]];
    return query.trim().split(/\s+/).every(word =>
        texts.some(text => text != null && text.toLowerCase().includes(word.toLowerCase())) || (token != null && matchesSearch(token, word)));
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
