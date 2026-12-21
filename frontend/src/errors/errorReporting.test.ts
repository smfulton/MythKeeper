import axios, { AxiosError } from "axios";
import { afterEach, describe, expect, it, vi } from "vitest";

import { isWorthReporting, pageName, reportError } from "./errorReporting";

afterEach(() => vi.restoreAllMocks());

describe("pageName", () => {
    it("leaves out ids and names", () => {
        expect(pageName("/c/kcVqFXRVZ6Kk/my-campaign/live")).toBe("/c/…/live");
        expect(pageName("/c/kcVqFXRVZ6Kk/my-campaign/characters/uCbi28oMXxj2/sheet")).toBe("/c/…/characters/…/sheet");
        expect(pageName("/c/kcVqFXRVZ6Kk")).toBe("/c/…");
        expect(pageName("/settings")).toBe("/settings");
    });
});

describe("isWorthReporting", () => {
    it("skips what the server already knows, and what isn't ours", () => {
        expect(isWorthReporting(new TypeError("x is undefined"))).toBe(true);
        expect(isWorthReporting(new AxiosError("failed"))).toBe(false);
        expect(isWorthReporting("a string")).toBe(false);
        expect(isWorthReporting(new Error("ResizeObserver loop limit exceeded"))).toBe(false);
        const foreign = new Error("oops");
        foreign.stack = "Error: oops\n at chrome-extension://abc/x.js:1:2";
        expect(isWorthReporting(foreign)).toBe(false);
    });
});

describe("reportError", () => {
    it("reports an error once, without a sign-in, and stops after a few", async () => {
        vi.stubGlobal("window", { location: { pathname: "/c/abc/name/live" } });
        const post = vi.spyOn(axios, "post").mockResolvedValue({ data: { code: "AAAA-BBBB" } });
        const error = new TypeError("first");
        expect(await reportError(error)).toBe("AAAA-BBBB");
        expect(await reportError(error)).toBe("AAAA-BBBB");
        expect(post).toHaveBeenCalledTimes(1);
        expect(post.mock.calls[0][1]).toMatchObject({ type: "TypeError", message: "first", page: "/c/…/live" });
        expect(JSON.stringify(post.mock.calls[0][2])).not.toContain("Authorization");

        for (let i = 0; i < 10; i++) {
            await reportError(new Error(`other ${i}`));
        }
        expect(post).toHaveBeenCalledTimes(5);
        vi.unstubAllGlobals();
    });
});
