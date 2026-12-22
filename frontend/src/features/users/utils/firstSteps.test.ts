import { describe, expect, it } from "vitest";

import type { FirstSteps } from "../services/firstStepsApi";
import { isFinished, nextStep } from "./firstSteps";

const first = (...done: boolean[]): FirstSteps => ({
    hidden: false,
    gm: true,
    campaign: { id: "a", name: "A" },
    steps: (["CREATE_CAMPAIGN", "INVITE_PLAYERS", "ADD_MAP"] as const).slice(0, done.length).map((kind, i) => ({ kind, done: done[i] }))
});

describe("first steps", () => {
    it("points at the first one that isn't done, also when a later one is", () => {
        expect(nextStep(first(true, false, true))).toBe("INVITE_PLAYERS");
        expect(nextStep(first(true, true, true))).toBeNull();
    });

    it("is finished only when there were steps and all are done", () => {
        expect(isFinished(first(true, true, true))).toBe(true);
        expect(isFinished(first(true, true, false))).toBe(false);
        expect(isFinished(first())).toBe(false);
    });
});
