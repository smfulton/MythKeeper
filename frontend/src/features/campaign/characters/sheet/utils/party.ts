import type { PartyConditions, PartyHp, PartyMember } from "../types/party";
import type { SheetPlayAction, SheetRow } from "../types/sheet";

/** As tokens write them: "Prone", or "Poisoned (3)" with the rounds left. */
export function conditionText({ name, rounds }: PartyConditions, row: SheetRow): string {
    const left = rounds === null ? null : row[rounds];
    return `${row[name] ?? "…"}${typeof left === "number" ? ` (${left})` : ""}`;
}

/**
 * What adding a condition sends. One that is there already only gets the new number of rounds, so its other
 * columns stay; null when there is nothing to change.
 */
export function addCondition(conditions: PartyConditions, typed: string, rounds: number | null): SheetPlayAction | null {
    const name = typed.trim();
    if (!name) {
        return null;
    }
    const field = conditions.field.key;
    const known = conditions.rows.find(row => String(row[conditions.name] ?? "").toLowerCase() === name.toLowerCase());
    const column = conditions.rounds;
    if (!known) {
        const row: SheetRow = { [conditions.name]: name };
        if (column !== null && rounds !== null) {
            row[column] = rounds;
        }
        return { field, action: "ADD_ROW", row };
    }
    const amount = column === null || rounds === null ? 0 : rounds - Number(known[column] ?? 0);
    return column === null || amount === 0 ? null : { field, action: "CHANGE", amount, column, row: known };
}

/** The same words as on tokens: at half or less, and at 0. */
export function hpHealth({ current, max }: PartyHp): "DOWN" | "BLOODIED" | null {
    if (current === null || max === null || max <= 0) {
        return null;
    }
    return current <= 0 ? "DOWN" : current * 2 <= max ? "BLOODIED" : null;
}

/** A rest some of the party can take, whatever their templates: the same words are the same rest. */
export interface PartyRestChoice {
    label: string;
    resting: { member: PartyMember; key: string }[];
}

export function partyRests(members: PartyMember[]): PartyRestChoice[] {
    const choices = new Map<string, PartyRestChoice>();
    for (const member of members) {
        for (const { key, label } of member.rests) {
            const id = label.toLowerCase();
            const choice = choices.get(id) ?? { label, resting: [] };
            choice.resting.push({ member, key });
            choices.set(id, choice);
        }
    }
    return [...choices.values()];
}
