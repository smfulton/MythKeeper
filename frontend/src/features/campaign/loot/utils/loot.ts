import type { Loot, LootCurrency, LootHolder, LootMoney, LootPlace } from "../types/loot";

export const STASH: LootPlace = { key: "stash", label: "Stash", holder: {} };

export const characterKey = (id: string) => `character-${id}`;

export const treasureKey = (id: string) => `treasure-${id}`;

/** Where this reader may send something: the stash, characters (for players only those someone plays) and a GM's treasures. */
export function placesFor(loot: Loot, isGm: boolean): LootPlace[] {
    return [
        STASH,
        ...loot.characters
            .filter(character => isGm || character.playedBy !== null)
            .map(character => ({ key: characterKey(character.id), label: character.name, holder: { characterId: character.id } as LootHolder })),
        ...loot.treasures
            .map(treasure => ({ key: treasureKey(treasure.id), label: `Prepared: ${treasure.name}`, holder: { treasureId: treasure.id } as LootHolder }))
    ];
}

/** The likeliest place for something from here: to my character from the stash, and to the stash from anywhere else. */
export function likelyPlace(loot: Loot, from: string): string {
    const mine = loot.characters.find(character => character.mine);
    return from === STASH.key && mine ? characterKey(mine.id) : from === STASH.key ? "" : STASH.key;
}

/** A whole number of at least 1, or null. */
export function wholeNumber(text: string): number | null {
    const value = Number(text);
    return text.trim() !== "" && Number.isSafeInteger(value) && value > 0 ? value : null;
}

/** As the server splits: everyone the same whole number, and the rest stays. */
export function share(amount: number, people: number): { each: number; rest: number } {
    return people > 0 ? { each: Math.floor(amount / people), rest: amount % people } : { each: 0, rest: amount };
}

/** "1,200 Gold, 3 Silver", in the order of the currencies. */
export function moneyText(money: LootMoney[], currencies: LootCurrency[]): string {
    return currencies
        .flatMap(currency => money.filter(part => part.currencyId === currency.id && part.amount > 0)
            .map(part => `${part.amount.toLocaleString("en-US")} ${currency.name}`))
        .join(", ");
}

/** "Gold, Silver,, gold" as names to add: no blanks and none twice. */
export function namesIn(text: string): string[] {
    const seen = new Set<string>();
    return text.split(",").map(name => name.trim()).filter(name => {
        const key = name.toLowerCase();
        return name !== "" && !seen.has(key) && seen.add(key);
    });
}
