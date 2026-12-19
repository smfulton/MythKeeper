import { describe, expect, it } from "vitest";

import type { MapFog, MapGrid } from "../../maps/types/map";
import { fogRectangle, newerFog, revealedCells, thinStroke } from "./fog";

const map = { width: 1000, height: 500 };
const grid: MapGrid = { cell: 50, offsetX: 10, offsetY: 0, visible: true, snap: true, distance: 5, unit: "ft", diagonals: "EQUAL" };
const fog: MapFog = { enabled: true, cols: 10, rows: 2, revealed: "", version: 3 };

describe("fog", () => {
    it("reads the server's bitmap: lowest bit first, and hidden past its end", () => {
        // Cells 1, 2 and 8 of 20.
        const cells = revealedCells({ ...fog, revealed: btoa(String.fromCharCode(0b110, 0b1)) });
        expect([...cells]).toEqual([0, 1, 1, 0, 0, 0, 0, 0, 1, 0, ...Array(10).fill(0)]);
        expect(revealedCells(fog).some(Boolean)).toBe(false);
        expect(revealedCells({ ...fog, enabled: false, revealed: null }).every(Boolean)).toBe(true);
    });

    it("keeps the newer copy", () => {
        const newer = { ...fog, version: 4 };
        expect(newerFog(fog, newer)).toBe(newer);
        expect(newerFog(newer, fog)).toBe(newer);
    });

    it("covers the squares a rectangle touches when the grid snaps, in any direction", () => {
        const [a, b] = fogRectangle({ x: 0.2, y: 0.3 }, { x: 0.1, y: 0.1 }, grid, map);
        expect([a.x * 1000, a.y * 500, b.x * 1000, b.y * 500].map(Math.round)).toEqual([60, 50, 210, 150]);
        const [c, d] = fogRectangle({ x: 0.1, y: 0.1 }, { x: 0.1, y: 0.1 }, grid, map);
        expect(Math.round((d.x - c.x) * 1000)).toBe(50);
        expect(fogRectangle({ x: 0, y: 0 }, { x: 1, y: 1 }, grid, map)).toEqual([{ x: 0, y: 0 }, { x: 1, y: 1 }]);
    });

    it("leaves a rectangle alone without a grid, or one that doesn't snap", () => {
        const drawn = [{ x: 0.1, y: 0.2 }, { x: 0.33, y: 0.4 }];
        expect(fogRectangle({ x: 0.33, y: 0.2 }, { x: 0.1, y: 0.4 }, null, map)).toEqual(drawn);
        expect(fogRectangle({ x: 0.33, y: 0.2 }, { x: 0.1, y: 0.4 }, { ...grid, snap: false }, map)).toEqual(drawn);
    });

    it("thins long strokes but keeps their ends", () => {
        const stroke = Array.from({ length: 1201 }, (_, i) => ({ x: i / 1200, y: 0 }));
        const thin = thinStroke(stroke);
        expect(thin).toHaveLength(500);
        expect([thin[0].x, thin[499].x]).toEqual([0, 1]);
        expect(thinStroke(stroke.slice(0, 5))).toHaveLength(5);
    });
});
