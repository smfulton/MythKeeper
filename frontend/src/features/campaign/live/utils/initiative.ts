import type { MapTokenResponse, TokenKind } from "../../maps/tokens/token";

const KIND_ORDER: Record<TokenKind, number> = { PC: 0, NPC: 1, ENEMY: 2 };

/** Who acts when, as the server sorts it: highest first; ties go to characters, NPCs, then enemies, by number. */
export function turnOrder(tokens: MapTokenResponse[]): MapTokenResponse[] {
    return tokens
        .filter(token => token.initiative != null)
        .sort((a, b) => b.initiative! - a.initiative! || KIND_ORDER[a.kind] - KIND_ORDER[b.kind] || a.number - b.number);
}

/** "Poisoned (3)" without its rounds, for comparing names. */
export function conditionName(condition: string): string {
    return condition.replace(/\s*\(\d{1,3}\)$/, "").trim();
}

/** A condition that lasts a number of the token's own turns is kept as "Poisoned (3)". */
export function timedCondition(name: string, rounds: string): string {
    const count = Number(rounds);
    return rounds.trim() !== "" && Number.isInteger(count) && count > 0 && count < 1000 ? `${name.trim()} (${count})` : name.trim();
}

/** Adds a condition; the same one again replaces it (new rounds). */
export function withCondition(conditions: string[], added: string): string[] {
    const name = conditionName(added).toLowerCase();
    return [...conditions.filter(existing => conditionName(existing).toLowerCase() !== name), added];
}
