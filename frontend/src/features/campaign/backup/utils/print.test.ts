import { describe, expect, it } from "vitest";

import type { GameSessionResponse } from "../../sessions/types/session";
import { inPlayOrder, placePath, playedOnText } from "./print";

describe("printing", () => {
    it("puts sessions in play order", () => {
        const sessions = [3, 1, 2].map(n => ({ sessionNumber: n }) as GameSessionResponse);
        expect(inPlayOrder(sessions).map(s => s.sessionNumber)).toEqual([1, 2, 3]);
    });

    it("names a place with what it is inside", () => {
        const places = [
            { id: "mill", name: "The Mill", parentId: "vale" },
            { id: "vale", name: "Greyvale", parentId: null },
            { id: "loop", name: "Loop", parentId: "loop" }
        ];
        expect(placePath("mill", places)).toBe("Greyvale › The Mill");
        expect(placePath("loop", places)).toBe("Loop");
        expect(placePath("gone", places)).toBe("");
    });

    it("words the day played", () => {
        expect(playedOnText(null)).toBeNull();
        expect(playedOnText("2026-11-20")).toContain("2026");
    });
});
