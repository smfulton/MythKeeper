import { describe, expect, it } from "vitest";

import { goneIn, kindLabel } from "./trash";

describe("recently deleted", () => {
    it("says how long is left", () => {
        const now = new Date("2026-12-01T12:00:00Z");
        expect(goneIn("2026-12-31T12:00:00Z", now)).toBe("Gone in 30 days");
        expect(goneIn("2026-12-31T11:59:00Z", now)).toBe("Gone in 30 days");
        expect(goneIn("2026-12-02T18:00:00Z", now)).toBe("Gone in 2 days");
        expect(goneIn("2026-12-01T20:00:00Z", now)).toBe("Gone within a day");
        expect(goneIn("2026-11-30T12:00:00Z", now)).toBe("Gone within a day");
    });

    it("names each kind", () => {
        expect(kindLabel("LOCATION")).toBe("Location");
        expect(kindLabel("NPC")).toBe("NPC");
    });
});
