import { describe, expect, it } from "vitest";

import type { MapTokenResponse } from "../../maps/tokens/token";
import { timedCondition, turnOrder, withCondition } from "./initiative";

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

    it("adds rounds to a condition, and replaces the same condition", () => {
        expect(timedCondition(" Poisoned ", "3")).toBe("Poisoned (3)");
        expect(timedCondition("Prone", "")).toBe("Prone");
        expect(timedCondition("Prone", "x")).toBe("Prone");
        expect(withCondition(["Poisoned (1)", "Prone"], "poisoned (3)")).toEqual(["Prone", "poisoned (3)"]);
    });
});
