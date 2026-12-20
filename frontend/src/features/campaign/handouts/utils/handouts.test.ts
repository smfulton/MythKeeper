import { describe, expect, it } from "vitest";

import { handoutPicture } from "../services/handoutApi";
import type { HandoutResponse } from "../types/handout";
import { countNew, isShown, readSeen, whoHasIt } from "./handouts";

function handout(changes: Partial<HandoutResponse> = {}): HandoutResponse {
    return {
        id: "h1", campaignId: "c1", title: "Letter", body: "Come alone.", imageId: null,
        everyone: false, shownAt: null, shownTo: [], createdAt: "2026-12-19T20:00:00Z", ...changes
    };
}

describe("whoHasIt", () => {
    it("names the players for a GM", () => {
        expect(whoHasIt(handout())).toBe("Not shown yet");
        expect(whoHasIt(handout({ shownTo: [{ username: "al", displayName: "Alice" }, { username: "bob", displayName: null }] }))).toBe("Alice, bob");
        expect(whoHasIt(handout({ everyone: true }))).toBe("Everyone has it");
    });

    it("tells a player only whether everyone has it", () => {
        expect(whoHasIt(handout({ shownTo: null }))).toBe("Not everyone has it");
        expect(whoHasIt(handout({ shownTo: null, everyone: true }))).toBe("Everyone has it");
    });
});

describe("isShown", () => {
    it("goes by when it was shown", () => {
        expect(isShown(handout())).toBe(false);
        expect(isShown(handout({ shownAt: "2026-12-19T20:00:00Z" }))).toBe(true);
    });
});

describe("new handouts", () => {
    it("are those not opened yet", () => {
        expect(countNew([handout(), handout({ id: "h2" })], new Set(["h2", "deleted"]))).toBe(1);
    });

    it("survive an unreadable browser setting", () => {
        expect(readSeen('["h1","h2"]')).toEqual(new Set(["h1", "h2"]));
        for (const bad of [null, "", "{", "7", "null", '{"a":1}']) {
            expect(readSeen(bad)).toEqual(new Set());
        }
        expect(readSeen('["h1", 3]')).toEqual(new Set(["h1"]));
    });
});

describe("handoutPicture", () => {
    it("is loaded through the handout", () => {
        expect(handoutPicture(handout())).toBeNull();
        expect(handoutPicture(handout({ imageId: "i1" }))).toEqual({ id: "i1", path: "/v1/campaigns/c1/handouts/h1/image/i1" });
    });
});
