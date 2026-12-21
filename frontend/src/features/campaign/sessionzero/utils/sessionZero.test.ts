import { describe, expect, it } from "vitest";

import type { MemberAnswer, SessionZero } from "../types/sessionZero";
import { acceptedCount, answerState, needsMyAnswer } from "./sessionZero";

const member = (role: MemberAnswer["role"], acceptedVersion: number | null): MemberAnswer =>
    ({ username: "u", displayName: "U", role, acceptedVersion, acceptedAt: null });

describe("session zero", () => {
    it("tells accepted, outdated and missing apart", () => {
        expect(answerState(null, 2)).toBe("missing");
        expect(answerState(1, 2)).toBe("outdated");
        expect(answerState(2, 2)).toBe("accepted");
    });

    it("asks me only when something is written that I haven't accepted", () => {
        const zero = { version: 0, myAcceptedVersion: null } as SessionZero;
        expect(needsMyAnswer(zero)).toBe(false);
        expect(needsMyAnswer({ ...zero, version: 2, myAcceptedVersion: 1 })).toBe(true);
        expect(needsMyAnswer({ ...zero, version: 2, myAcceptedVersion: 2 })).toBe(false);
    });

    it("counts everyone but the owner", () => {
        expect(acceptedCount([member("OWNER", null), member("DM", 2), member("PLAYER", 1), member("PLAYER", null)], 2))
            .toEqual({ accepted: 1, total: 3 });
    });
});
