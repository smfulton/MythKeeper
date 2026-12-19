import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { createPictureStore } from "./pictureStore";

describe("createPictureStore", () => {
    const load = vi.fn<(path: string) => Promise<Blob>>();
    const revoked: string[] = [];
    let made = 0;
    const urls = { createObjectURL: () => `blob:${++made}`, revokeObjectURL: (url: string) => { revoked.push(url); } };

    beforeEach(() => {
        vi.useFakeTimers();
        load.mockReset().mockResolvedValue(new Blob());
        revoked.length = 0;
        made = 0;
    });
    afterEach(() => vi.useRealTimers());

    it("loads a shared picture once, through whoever asks first", async () => {
        const store = createPictureStore(load, urls);
        const first = store.acquire("a", "/token/1");
        const second = store.acquire("a", "/token/2");
        expect(await first.url).toBe(await second.url);
        expect(load.mock.calls).toEqual([["/token/1"]]);
        expect(await store.acquire("b", "/token/3").url).not.toBe(await first.url);
    });

    it("keeps it while one still shows it, and a while after the last", async () => {
        const store = createPictureStore(load, urls);
        const first = store.acquire("a", "/1");
        const second = store.acquire("a", "/1");
        first.release();
        first.release(); // twice counts once
        await vi.advanceTimersByTimeAsync(120_000);
        expect(revoked).toEqual([]);

        second.release();
        await vi.advanceTimersByTimeAsync(30_000);
        const back = store.acquire("a", "/1");
        await vi.advanceTimersByTimeAsync(120_000);
        expect(revoked).toEqual([]);
        expect(load).toHaveBeenCalledTimes(1);

        back.release();
        await vi.advanceTimersByTimeAsync(61_000);
        expect(revoked).toEqual(["blob:1"]);
        await store.acquire("a", "/1").url;
        expect(load).toHaveBeenCalledTimes(2);
    });

    it("tries again after a failure", async () => {
        const store = createPictureStore(load, urls);
        load.mockRejectedValueOnce(new Error("404"));
        await expect(store.acquire("a", "/hidden").url).rejects.toThrow();
        expect(await store.acquire("a", "/visible").url).toBe("blob:1");
    });
});
