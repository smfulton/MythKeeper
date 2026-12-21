import { describe, expect, it } from "vitest";

import { newPasswordProblem, tokenFromHash } from "./resetLink";

describe("password reset link", () => {
    it("reads the token from the fragment", () => {
        expect(tokenFromHash("#token=BAGGvkayF1J1aaa9k1hhj5NxCNq_M7wkbRbcodThaX4")).toBe("BAGGvkayF1J1aaa9k1hhj5NxCNq_M7wkbRbcodThaX4");
        expect(tokenFromHash("")).toBeNull();
        expect(tokenFromHash("#token=short")).toBeNull();
        expect(tokenFromHash("#token=<script>alert(1)</script>xxxxxxxxxxxx")).toBeNull();
    });

    it("checks the new password", () => {
        expect(newPasswordProblem("short", "short")).toContain("8 characters");
        expect(newPasswordProblem("long-enough-1", "long-enough-2")).toContain("not the same");
        expect(newPasswordProblem("long-enough-1", "long-enough-1")).toBeNull();
    });
});
