import type { MapTokenResponse, TokenKind } from "../../maps/tokens/token";

const KIND_ORDER: Record<TokenKind, number> = { PC: 0, NPC: 1, ENEMY: 2 };

/** Who acts when, as the server sorts it: highest first; ties go to characters, NPCs, then enemies, by number. */
export function turnOrder(tokens: MapTokenResponse[]): MapTokenResponse[] {
    const rolled = tokens.filter(token => token.initiative != null);
    // A group's tokens stay together, ranked by its lowest number, as the server does.
    const first = new Map<string, number>();
    for (const token of rolled) {
        if (token.groupId != null) {
            first.set(token.groupId, Math.min(first.get(token.groupId) ?? Infinity, token.number));
        }
    }
    const rank = (token: MapTokenResponse) => token.groupId == null ? Infinity : first.get(token.groupId)!;
    return rolled.sort((a, b) => b.initiative! - a.initiative! || KIND_ORDER[a.kind] - KIND_ORDER[b.kind]
        || (rank(a) === rank(b) ? 0 : rank(a) < rank(b) ? -1 : 1) || a.number - b.number);
}

/** Enemies of one group with the same initiative take one turn together. */
export function sameTurn(a: MapTokenResponse, b: MapTokenResponse): boolean {
    return a.groupId != null && a.groupId === b.groupId && a.initiative === b.initiative;
}

/** The order cut into turns: a group's tokens with one initiative are one turn. */
export function turns(order: MapTokenResponse[]): MapTokenResponse[][] {
    const result: MapTokenResponse[][] = [];
    for (const token of order) {
        const last = result[result.length - 1];
        if (last && sameTurn(last[0], token)) {
            last.push(token);
        } else {
            result.push([token]);
        }
    }
    return result;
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
