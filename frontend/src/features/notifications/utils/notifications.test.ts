import { describe, expect, it } from "vitest";

import type { Notification } from "../types/notification";
import { ago, linkOf, seenAt, textOf } from "./notifications";

function notification(fields: Partial<Notification>): Notification {
    return {
        id: "n1", kind: "SESSION_PLANNED", campaignId: "abc", campaignName: "The Hollow King", createdAt: "2026-12-19T12:00:00Z",
        read: false, title: null, startsAt: null, who: null, text: null, sessionId: null, ...fields
    };
}

describe("textOf", () => {
    it("shows the start in the reader's time zone", () => {
        const planned = notification({ title: "The gate", startsAt: "2026-12-25T00:00:00Z" });
        const text = (zone: string) => textOf(planned, "en-US", zone).replace(/\s/g, " ");
        expect(text("America/New_York")).toBe("Planned: The gate, Thu, Dec 24, 7:00 PM. Can you make it?");
        expect(text("Europe/Berlin")).toBe("Planned: The gate, Fri, Dec 25, 1:00 AM. Can you make it?");
    });

    it("says who wrote what", () => {
        expect(textOf(notification({ kind: "WHISPERED", who: "Pip", text: "meet me outside" }))).toBe("Pip whispered to you: meet me outside");
        expect(textOf(notification({ kind: "YOUR_TURN", title: "Nyx" }))).toBe("It's Nyx's turn");
    });
});

describe("linkOf", () => {
    it("leads to the live table, the session's log or the page it is about", () => {
        expect(linkOf(notification({ kind: "YOUR_TURN" }))).toBe("/c/abc/the-hollow-king/live");
        expect(linkOf(notification({ kind: "MENTIONED" }))).toBe("/c/abc/the-hollow-king/live");
        expect(linkOf(notification({ kind: "MENTIONED", sessionId: "s1" }))).toBe("/c/abc/the-hollow-king/sessions/s1");
        expect(linkOf(notification({ kind: "HANDOUT_SHOWN" }))).toBe("/c/abc/the-hollow-king/handouts");
        expect(linkOf(notification({ kind: "MEMBER_JOINED" }))).toBe("/c/abc/the-hollow-king/members");
        expect(linkOf(notification({ kind: "POLL_OPENED" }))).toBe("/c/abc/the-hollow-king/schedule");
    });
});

describe("seenAt", () => {
    const list = [
        notification({ id: "turn", kind: "YOUR_TURN" }),
        notification({ id: "chat", kind: "MENTIONED" }),
        notification({ id: "old chat", kind: "MENTIONED", sessionId: "s1" }),
        notification({ id: "read", kind: "MENTIONED", read: true }),
        notification({ id: "session", kind: "SESSION_PLANNED" }),
        notification({ id: "elsewhere", kind: "YOUR_TURN", campaignId: "xyz" })
    ];

    it("takes what the live table of that campaign shows", () => {
        expect(seenAt("/c/abc/the-hollow-king/live", list)).toEqual(["turn", "chat"]);
        expect(seenAt("/c/xyz/other/live", list)).toEqual(["elsewhere"]);
    });

    it("takes nothing on other pages", () => {
        expect(seenAt("/c/abc/the-hollow-king", list)).toEqual([]);
        expect(seenAt("/dashboard", list)).toEqual([]);
    });
});

describe("ago", () => {
    it("rounds down", () => {
        const at = (minutes: number) => ago("2026-12-19T12:00:00Z", Date.parse("2026-12-19T12:00:00Z") + minutes * 60_000);
        expect([at(-1), at(0.5), at(59), at(60), at(1439), at(2880)]).toEqual(["just now", "just now", "59 min ago", "1 h ago", "23 h ago", "2 d ago"]);
    });
});
