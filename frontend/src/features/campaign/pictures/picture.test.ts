import { describe, expect, it } from "vitest";

import type { MapTokenResponse } from "../maps/tokens/token";
import { fitWithin } from "./picture";
import { tokenPicture } from "./pictureApi";

describe("fitWithin", () => {
    it("makes the longest side fit and keeps the shape", () => {
        expect(fitWithin(4000, 3000, 512)).toEqual({ width: 512, height: 384 });
        expect(fitWithin(600, 1200, 512)).toEqual({ width: 256, height: 512 });
    });

    it("never enlarges, and never ends up with nothing", () => {
        expect(fitWithin(64, 48, 512)).toEqual({ width: 64, height: 48 });
        expect(fitWithin(9000, 2, 512)).toEqual({ width: 512, height: 1 });
    });
});

describe("tokenPicture", () => {
    it("goes through the token, so only who sees the token can load it", () => {
        const token = { id: "t", mapId: "m", characterId: "c", imageId: "i" } as MapTokenResponse;
        expect(tokenPicture("camp", token)).toEqual({ id: "i", path: "/v1/campaigns/camp/maps/m/tokens/t/image/i" });
        expect(tokenPicture("camp", { ...token, imageId: null })).toBeNull();
    });
});
