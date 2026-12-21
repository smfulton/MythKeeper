import { describe, expect, it } from "vitest";

import { formatBytes, isDiskLow, since } from "./serverStatus";

const GB = 1024 ** 3;

describe("server status", () => {
    it("writes sizes", () => {
        expect(formatBytes(500)).toBe("500 B");
        expect(formatBytes(1.5 * GB)).toBe("1.5 GB");
        expect(formatBytes(43 * 1024 ** 2)).toBe("43 MB");
    });

    it("warns when the disk is nearly full", () => {
        expect(isDiskLow(1 * GB, 10 * GB)).toBe(true);
        expect(isDiskLow(5 * GB, 100 * GB)).toBe(true);
        expect(isDiskLow(50 * GB, 1000 * GB)).toBe(false);
        expect(isDiskLow(5 * GB, 20 * GB)).toBe(false);
    });

    it("says how long since", () => {
        const now = Date.parse("2026-12-21T12:00:00Z");
        expect(since("2026-12-21T11:59:00Z", now)).toBe("1 minute");
        expect(since("2026-12-21T07:00:00Z", now)).toBe("5 hours");
        expect(since("2026-12-18T12:00:00Z", now)).toBe("3 days");
    });
});
