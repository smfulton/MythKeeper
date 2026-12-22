import { describe, expect, it } from "vitest";

import { codeIn, joinPath } from "./invitation";

describe("codeIn", () => {
    it("reads a code, also from a whole link", () => {
        expect(codeIn(" abcde23456 ")).toBe("ABCDE23456");
        expect(codeIn("https://example.test" + joinPath("ABCDE23456"))).toBe("ABCDE23456");
        expect(codeIn("")).toBe("");
    });
});
