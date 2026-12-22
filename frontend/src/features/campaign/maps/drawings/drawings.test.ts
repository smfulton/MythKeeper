import { describe, expect, it } from "vitest";

import type { MapGrid } from "../types/map";
import type { MapDrawing } from "./drawing";
import { applyChange, artistsOf, firstColor, isDark, linePath, shapeOf, simplify, snapPoint, straighten } from "./drawings";

const map = { width: 1000, height: 500 };
const grid: MapGrid = { cell: 50, offsetX: 10, offsetY: 0, visible: true, snap: true, distance: 5, unit: "ft", diagonals: "EQUAL" };
const drawing = (id: string, version: number, more: Partial<MapDrawing> = {}): MapDrawing =>
    ({ id, username: "ann", name: "Ann", color: "#ef4444", size: 0.004, marker: false, gmOnly: false, lines: [[0, 0, 1, 1]], fill: [], version, ...more });

describe("shapes", () => {
    it("draws a closed rectangle, filled only when asked", () => {
        const { lines, fill } = shapeOf("RECTANGLE", { x: 0.1, y: 0.2 }, { x: 0.3, y: 0.4 }, map, 0.004, false);
        expect(lines).toEqual([[0.1, 0.2, 0.3, 0.2, 0.3, 0.4, 0.1, 0.4, 0.1, 0.2]]);
        expect(fill).toEqual([]);
        expect(shapeOf("RECTANGLE", { x: 0.1, y: 0.2 }, { x: 0.3, y: 0.4 }, map, 0.004, true).fill[0]).toHaveLength(8);
    });

    it("gives an arrow a head that is never longer than half of it", () => {
        const { lines } = shapeOf("ARROW", { x: 0.1, y: 0.5 }, { x: 0.11, y: 0.5 }, map, 0.016, false);
        expect(lines).toHaveLength(2);
        expect(lines[1][0]).toBeGreaterThan(0.105);
    });

    it("keeps shapes that go over the edge on the map", () => {
        const { lines } = shapeOf("ELLIPSE", { x: 0.9, y: 0.9 }, { x: 1.2, y: 1.3 }, map, 0.004, false);
        expect(Math.max(...lines[0])).toBe(1);
    });

    it("straightens with Shift, in pixels and not in fractions", () => {
        const square = straighten("RECTANGLE", { x: 0.1, y: 0.1 }, { x: 0.2, y: 0.15 }, map);
        expect(square.x).toBeCloseTo(0.2);
        expect(square.y).toBeCloseTo(0.3);
        const level = straighten("LINE", { x: 0.1, y: 0.5 }, { x: 0.5, y: 0.52 }, map);
        expect(level.y).toBeCloseTo(0.5);
    });

    it("snaps to corners and halves of the squares", () => {
        expect(snapPoint({ x: 0.0665, y: 0.21 }, grid, map)).toEqual({ x: 0.06, y: 0.2 });
    });
});

describe("lines", () => {
    it("leaves out points that make no difference, and keeps corners", () => {
        const points = [0, 0.1, 0.2, 0.3].map(x => ({ x, y: 0.5 }));
        expect(simplify([...points, { x: 0.3, y: 0.9 }], map, 0.5)).toEqual([points[0], points[3], { x: 0.3, y: 0.9 }]);
        expect(simplify([points[0]], map, 0.5)).toHaveLength(1);
    });

    it("writes paths in pixels, also for a dot", () => {
        expect(linePath([[0.1, 0.5, 0.2, 0.5], [0.3, 0.3]], map)).toBe("M100 250L200 250M300 150L300 150");
        expect(linePath([[0, 0, 0.1, 0, 0.1, 0.1]], map, true)).toBe("M0 0L100 0L100 50Z");
    });
});

describe("changes", () => {
    const board = { drawings: [drawing("a", 2), drawing("b", 1)], gone: {} };

    it("adds, replaces and removes, and never goes back to an older copy", () => {
        const next = applyChange(board, { drawings: [drawing("a", 1), drawing("c", 1)], removed: [{ id: "b", version: 2 }] });
        expect(next.drawings.map(({ id, version }) => id + version)).toEqual(["a2", "c1"]);
        expect(applyChange(next, { drawings: [drawing("b", 1)], removed: [] }).drawings).toHaveLength(2);
        // An undo brings it back, and so does the light: that one has the same version.
        expect(applyChange(next, { drawings: [drawing("b", 2)], removed: [] }).drawings).toHaveLength(3);
        expect(applyChange(next, { drawings: [], removed: [{ id: "a", version: 1 }] }).drawings).toHaveLength(2);
    });
});

describe("people", () => {
    it("lists who drew, with their newest color first", () => {
        const list = artistsOf([drawing("a", 1), drawing("b", 1, { color: "#ffffff" }), drawing("c", 1, { username: undefined, name: undefined })]);
        expect(list).toEqual([
            { username: "ann", name: "Ann", colors: ["#ffffff", "#ef4444"], count: 2 },
            { username: undefined, name: "Someone who left", colors: ["#ef4444"], count: 1 }
        ]);
    });

    it("starts everyone with a steady color", () => {
        expect(firstColor("ann")).toBe(firstColor("ann"));
        expect(isDark("#18181b")).toBe(true);
        expect(isDark("#facc15")).toBe(false);
    });
});
