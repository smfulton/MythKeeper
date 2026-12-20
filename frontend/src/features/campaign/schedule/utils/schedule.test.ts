import { describe, expect, it } from "vitest";

import type { MemberAnswer } from "../types/schedule";
import { daysUntil, formatWhen, fromLocalInput, linkOf, toLocalInput, whoAnswered } from "./schedule";

// The space before AM/PM and around the dash differs between versions of the language data.
const plain = (text: string) => text.replace(/\s/g, " ");

describe("formatWhen", () => {
    it("shows the same instant in each reader's time zone", () => {
        const at = "2026-12-25T00:30:00Z";
        expect(plain(formatWhen(at, 60, "en-US", "America/New_York"))).toBe("Thu, Dec 24, 2026, 7:30 – 8:30 PM");
        expect(plain(formatWhen(at, 60, "en-GB", "Europe/Berlin"))).toContain("25 Dec 2026, 01:30–02:30");
    });

    it("names both days when it runs past midnight", () => {
        const text = plain(formatWhen("2026-12-24T22:00:00Z", 240, "en-US", "UTC"));
        expect(text).toContain("Dec 24");
        expect(text).toContain("Dec 25");
    });

    it("follows the clocks: a session over the change to summer time ends an hour later on the clock", () => {
        // 2026-03-08, 02:00 becomes 03:00 in New York.
        expect(plain(formatWhen("2026-03-08T06:00:00Z", 120, "en-US", "America/New_York"))).toContain("1:00 – 4:00 AM");
    });
});

describe("local input", () => {
    it("gives back the instant it was made from", () => {
        for (const iso of ["2026-01-05T18:00:00.000Z", "2026-07-05T03:45:00.000Z"]) {
            expect(fromLocalInput(toLocalInput(iso))).toBe(iso);
        }
    });

    it("is null while incomplete", () => {
        expect(fromLocalInput("")).toBeNull();
        expect(fromLocalInput("2026-13-99T99:00")).toBeNull();
    });
});

describe("daysUntil", () => {
    // Local times, so that the test holds in every time zone.
    const now = new Date(2026, 2, 28, 23, 0).getTime();
    const at = (day: number, hour: number) => new Date(2026, 2, day, hour).toISOString();

    it("counts calendar days, not hours", () => {
        expect(daysUntil(new Date(2026, 2, 28, 23, 30).toISOString(), now)).toBe("today");
        expect(daysUntil(at(29, 1), now)).toBe("tomorrow");
        expect(daysUntil(at(31, 1), now)).toBe("in 3 days");
    });

    it("says now once it has started", () => {
        expect(daysUntil(at(28, 22), now)).toBe("now");
    });
});

describe("whoAnswered", () => {
    it("also lists who hasn't", () => {
        const answers: MemberAnswer[] = [
            { username: "a", displayName: "Ann", answer: "YES" },
            { username: "b", displayName: "Bo", answer: null },
            { username: "c", displayName: "Cy", answer: "YES" }
        ];
        expect(whoAnswered(answers, "YES")).toEqual(["Ann", "Cy"]);
        expect(whoAnswered(answers, null)).toEqual(["Bo"]);
        expect(whoAnswered(answers, "NO")).toEqual([]);
    });
});

describe("linkOf", () => {
    it("links web addresses only", () => {
        expect(linkOf("https://meet.example/abc")).toBe("https://meet.example/abc");
        expect(linkOf("javascript:alert(1)")).toBeNull();
        expect(linkOf("Bob's place, https://maps.example")).toBeNull();
    });
});
