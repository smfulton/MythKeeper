import { describe, expect, it } from "vitest";

import type { PlayerCharacterResponse } from "../types/character";
import { groupCharacters } from "./groupCharacters";

function character(id: string, owner: string | null, requestedBy: string | null = null) {
    return { id, ownerUsername: owner, requestedByUsername: requestedBy } as PlayerCharacterResponse;
}

const ids = (list: PlayerCharacterResponse[]) => list.map(item => item.id);

describe("groupCharacters", () => {

    it("splits mine, unclaimed and the party, keeping the order", () => {
        const groups = groupCharacters([
            character("1", "ben"), character("2", null), character("3", "ana"), character("4", null), character("5", "gm")
        ], "ana");

        expect(ids(groups.mine)).toEqual(["3"]);
        expect(ids(groups.available)).toEqual(["2", "4"]);
        expect(ids(groups.party)).toEqual(["1", "5"]);
    });

    it("puts my own pending claim with mine, and someone else's with the unclaimed", () => {
        const list = [character("1", null, "ana")];

        expect(ids(groupCharacters(list, "ana").mine)).toEqual(["1"]);
        expect(ids(groupCharacters(list, "ben").available)).toEqual(["1"]);
    });
});
