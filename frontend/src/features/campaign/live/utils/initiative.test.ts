import { describe, expect, it } from "vitest";

import type { MapTokenResponse } from "../../maps/tokens/token";
import { timedCondition, turnOrder, turns, withCondition } from "./initiative";

const token = (id: string, kind: MapTokenResponse["kind"], number: number, initiative: number | null) =>
    ({ id, kind, number, initiative }) as MapTokenResponse;

describe("initiative", () => {
    it("sorts high to low, ties to characters first, and leaves out who hasn't rolled", () => {
        const order = turnOrder([
            token("e1", "ENEMY", 1, 12), token("p2", "PC", 2, 12), token("p1", "PC", 1, 12),
            token("n1", "NPC", 1, 20), token("e2", "ENEMY", 2, null), token("e3", "ENEMY", 3, -1)
        ]);
        expect(order.map(t => t.id)).toEqual(["n1", "p1", "p2", "e1", "e3"]);
    });

    it("keeps a group together by its lowest number, and makes its same initiative one turn", () => {
        const grouped = (id: string, number: number, groupId: string, initiative: number) =>
            ({ ...token(id, "ENEMY", number, initiative), groupId }) as MapTokenResponse;
        const order = turnOrder([
            grouped("e5", 5, "b", 12), grouped("e1", 1, "a", 12), token("e2", "ENEMY", 2, 12),
            grouped("e3", 3, "a", 12), grouped("e4", 4, "b", 12), grouped("e6", 6, "a", 9)
        ]);
        expect(order.map(t => t.id)).toEqual(["e1", "e3", "e4", "e5", "e2", "e6"]);
        expect(turns(order).map(turn => turn.map(t => t.id).join(""))).toEqual(["e1e3", "e4e5", "e2", "e6"]);
    });

    it("adds rounds to a condition, and replaces the same condition", () => {
        expect(timedCondition(" Poisoned ", "3")).toBe("Poisoned (3)");
        expect(timedCondition("Prone", "")).toBe("Prone");
        expect(timedCondition("Prone", "x")).toBe("Prone");
        expect(withCondition(["Poisoned (1)", "Prone"], "poisoned (3)")).toEqual(["Prone", "poisoned (3)"]);
    });
});
