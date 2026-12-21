import { describe, expect, it } from "vitest";

import type { Loot, LootCarrier } from "../types/loot";
import { likelyPlace, moneyText, namesIn, placesFor, share, STASH, wholeNumber } from "./loot";

const carrier = (id: string, playedBy: string | null, mine = false): LootCarrier =>
    ({ id, name: id, playedBy, mine, editable: mine, money: [], items: [] });

const loot = (characters: LootCarrier[], treasures: Loot["treasures"] = []): Loot =>
    ({ currencies: [], stash: { money: [], items: [] }, characters, treasures, log: [] });

describe("placesFor", () => {
    const all = loot([carrier("Thorin", "Ana", true), carrier("Spare", null)], [{ id: "h", name: "Hoard", money: [], items: [] }]);

    it("offers a player the stash and the characters someone plays", () => {
        expect(placesFor({ ...all, treasures: [] }, false).map(place => place.label)).toEqual(["Stash", "Thorin"]);
    });

    it("offers a GM every character and the treasures", () => {
        expect(placesFor(all, true).map(place => place.holder)).toEqual([{}, { characterId: "Thorin" }, { characterId: "Spare" }, { treasureId: "h" }]);
    });
});

describe("likelyPlace", () => {
    it("is my character from the stash, and the stash from elsewhere", () => {
        const mine = loot([carrier("Lyra", "Ben"), carrier("Thorin", "Ana", true)]);
        expect(likelyPlace(mine, STASH.key)).toBe("character-Thorin");
        expect(likelyPlace(mine, "character-Thorin")).toBe("stash");
    });

    it("is left open from the stash without a character of my own", () => {
        expect(likelyPlace(loot([carrier("Lyra", "Ben")]), STASH.key)).toBe("");
    });
});

describe("share", () => {
    it("always adds up", () => {
        for (const [amount, people] of [[100, 3], [2, 3], [9, 3], [0, 2], [1_000_000_000_001, 7]]) {
            const { each, rest } = share(amount, people);
            expect(each * people + rest).toBe(amount);
            expect(rest).toBeLessThan(people);
        }
    });

    it("keeps all of it when nobody is chosen", () => {
        expect(share(5, 0)).toEqual({ each: 0, rest: 5 });
    });
});

describe("wholeNumber", () => {
    it("takes whole numbers from 1", () => {
        expect(wholeNumber("12")).toBe(12);
        expect(["", " ", "0", "-3", "1.5", "x", "1e30"].map(wholeNumber)).toEqual(Array(7).fill(null));
    });
});

describe("moneyText", () => {
    it("follows the order of the currencies and leaves out what there is none of", () => {
        const currencies = [{ id: "g", name: "Gold" }, { id: "s", name: "Silver" }, { id: "c", name: "Copper" }];
        expect(moneyText([{ currencyId: "c", amount: 3 }, { currencyId: "g", amount: 1200 }, { currencyId: "s", amount: 0 }], currencies))
            .toBe("1,200 Gold, 3 Copper");
    });
});

describe("namesIn", () => {
    it("skips blanks and names given twice", () => {
        expect(namesIn(" Gold, Silver,, gold ,")).toEqual(["Gold", "Silver"]);
        expect(namesIn(" , ")).toEqual([]);
    });
});
