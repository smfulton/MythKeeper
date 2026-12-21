import type { AdvancingCharacter, Award, AwardKind } from "../types/advancement";

export const number = (value: number) => value.toLocaleString("en-US");

/** "Thorin", "Thorin and Lyra", "Thorin, Lyra and Mira". */
export function names(list: string[]): string {
    return list.length <= 1 ? list.join("") : `${list.slice(0, -1).join(", ")} and ${list[list.length - 1]}`;
}

/** What each of {@code count} gets, as the server works it out: split XP drops what doesn't divide. */
export function eachGets(amount: number, count: number, split: boolean): number {
    return count === 0 ? 0 : split ? Math.floor(amount / count) : amount;
}

export function amountText(kind: AwardKind, amount: number): string {
    return kind === "LEVEL" ? (amount === 1 ? "1 level" : `${amount} levels`) : `${number(amount)} XP`;
}

/** What the award form will do, or null when it can't. */
export function awardPreview(kind: AwardKind, amount: number, split: boolean, chosen: string[]): string | null {
    const each = eachGets(amount, chosen.length, split);
    if (each <= 0) {
        return null;
    }
    const rest = split ? amount - each * chosen.length : 0;
    return `${names(chosen)} ${chosen.length === 1 ? "gets" : "get"} ${amountText(kind, each)}${chosen.length > 1 ? " each" : ""}`
        + (rest > 0 ? `; ${number(rest)} XP left over is dropped.` : ".");
}

/** The XP line under a character, in XP campaigns. */
export function xpText(character: AdvancingCharacter): string {
    const xp = `${number(character.xp)} XP`;
    if (character.nextLevelAt === null) {
        return xp;
    }
    return character.xp >= character.nextLevelAt
        ? `${xp} · ready for level ${character.level + 1}`
        : `${xp} · level ${character.level + 1} at ${number(character.nextLevelAt)}`;
}

/** One line of the history: "+1 level: Thorin and Lyra", with each share when they differ. */
export function awardText(award: Award): string {
    const amounts = new Set(award.shares.map(share => share.amount));
    if (amounts.size === 1) {
        return `+${amountText(award.kind, award.shares[0].amount)}${award.shares.length > 1 ? " each" : ""}: ${names(award.shares.map(share => share.name))}`;
    }
    return award.shares.map(share => `${share.name} +${amountText(award.kind, share.amount)}`).join(", ");
}
