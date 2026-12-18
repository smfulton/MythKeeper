import { describe, expect, it } from "vitest";

import type { MapGrid } from "../../maps/types/map";
import { CREATURE_SIZES } from "../../types/creatureSize";
import { gridFromBox, gridSquares, measurement, snapCentre, snapResized, squaresBetween, wholeSquares, type MapPoint } from "./grid";

const map = { width: 1000, height: 500 };
const grid: MapGrid = { cell: 50, offsetX: 10, offsetY: 0, visible: true, snap: true, distance: 5, unit: "ft", diagonals: "EQUAL" };
const at = (x: number, y: number) => ({ x: x / 1000, y: y / 500 });

function expectPlace(point: MapPoint, x: number, y: number) {
    expect(point.x * 1000).toBeCloseTo(x);
    expect(point.y * 500).toBeCloseTo(y);
}

describe("grid", () => {
    it("snaps odd sizes to the middle of a square, even sizes to a corner and Tiny to a quarter", () => {
        const places = { TINY: [122.5, 62.5], SMALL: [135, 75], MEDIUM: [135, 75], LARGE: [110, 50], HUGE: [135, 75], GARGANTUAN: [110, 50] };
        for (const { value, squares } of CREATURE_SIZES) {
            expectPlace(snapCentre(at(120, 60), squares, grid, map), places[value][0], places[value][1]);
        }
        expectPlace(snapCentre(at(120, 60), 5, grid, map), 135, 75);
        expectPlace(snapCentre(at(120, 60), 6, grid, map), 110, 50);
    });

    it("fits four Tiny tokens in one square", () => {
        const places = [[112, 52], [158, 52], [112, 98], [158, 98]].map(([x, y]) => snapCentre(at(x, y), 0.5, grid, map));
        expect(places.map(p => [Math.round(p.x * 10000) / 10, Math.round(p.y * 5000) / 10])).toEqual(
            [[122.5, 62.5], [147.5, 62.5], [122.5, 87.5], [147.5, 87.5]]);
    });

    it("sizes tokens by what a square stands for", () => {
        const covered = (distance: number, unit: string) => CREATURE_SIZES.map(({ squares }) => gridSquares(squares, { ...grid, distance, unit }));
        expect(covered(5, "ft")).toEqual([0.5, 1, 1, 2, 3, 4]);
        expect(covered(10, "ft")).toEqual([0.25, 0.5, 0.5, 1, 1.5, 2]);
        expect(covered(2.5, "Feet")).toEqual([1, 2, 2, 4, 6, 8]);
        expect(covered(1.5, "m")).toEqual([0.5, 1, 1, 2, 3, 4]);
        expect(covered(3, "metres")).toEqual([0.25, 0.5, 0.5, 1, 1.5, 2]);
        expect(covered(10, "hexes")).toEqual([0.5, 1, 1, 2, 3, 4]);
    });

    it("snaps by what a square stands for", () => {
        const big = { ...grid, distance: 10 };
        expectPlace(snapCentre(at(120, 60), 1, big, map), 122.5, 62.5); // Medium: four to a square
        expectPlace(snapCentre(at(120, 60), 2, big, map), 135, 75); // Large: one square
        expectPlace(snapCentre(at(120, 60), 3, big, map), 122.5, 62.5); // Huge: edges on half squares
        expectPlace(snapCentre(at(120, 60), 4, big, map), 110, 50); // Gargantuan: 2 × 2
        expectPlace(snapCentre(at(120, 60), 2, { ...grid, distance: 15 }, map), 135, 75); // Large in a 15 ft square
    });

    it("lines a resized token up, and back where it was", () => {
        const start = at(135, 75);
        for (const { squares } of CREATURE_SIZES) {
            const grown = snapResized(start, squares, grid, map);
            expect(snapCentre(grown, squares, grid, map).x).toBeCloseTo(grown.x);
            expectPlace(snapResized(grown, 1, grid, map), 135, 75);
        }
    });

    it("keeps snapped points on the map", () => {
        expectPlace(snapCentre(at(1000, 500), 1, grid, map), 985, 475);
        expectPlace(snapCentre(at(1000, 500), 0.5, grid, map), 997.5, 487.5);
    });

    it("counts diagonals by the chosen rule", () => {
        const from = at(10, 0);
        const to = at(10 + 4 * 50, 3 * 50);
        expect(squaresBetween(from, to, grid, map)).toBeCloseTo(4);
        expect(squaresBetween(from, to, { ...grid, diagonals: "ALTERNATE" }, map)).toBeCloseTo(5);
        expect(squaresBetween(from, to, { ...grid, diagonals: "EXACT" }, map)).toBeCloseTo(5);
    });

    it("measures from the exact start, as far as the drag went", () => {
        expect(measurement("RULER", at(0, 0), at(300, 0), grid, map)?.label).toBe("30 ft");
        expect(measurement("CIRCLE", at(203, 207), at(315, 207), grid, map)?.label).toBe("11.2 ft radius");
        const cone = measurement("CONE", at(203, 207), at(315, 207), grid, map);
        expect(cone?.label).toBe("11.2 ft cone");
        expect(cone?.path).toMatch(/^M203 207L/);
        expect(measurement("CUBE", at(200, 200), at(100, 180), grid, map)).toEqual({
            path: "M200 200L100 200L100 100L200 100Z", label: "10 ft cube"
        });
    });

    it("draws nothing for a click", () => {
        expect(measurement("LINE", at(5, 5), at(5, 5), grid, map)).toBeNull();
    });

    it("rounds a drag to whole squares without moving its start", () => {
        expectPlace(wholeSquares("CONE", at(203, 207), at(315, 207), grid, map), 303, 207);
        expectPlace(wholeSquares("CUBE", at(203, 207), at(333, 217), grid, map), 353, 207 + 10 * 150 / 130);
        expectPlace(wholeSquares("RULER", at(203, 207), at(333, 337), grid, map), 353, 357);
        // Rounding up would leave the map.
        expectPlace(wholeSquares("LINE", at(915, 207), at(1000, 207), grid, map), 965, 207);
        expectPlace(wholeSquares("CIRCLE", at(203, 207), at(203, 207), grid, map), 203, 207);
    });

    it("fits a grid to a box drawn over some squares", () => {
        expect(gridFromBox(at(360, 250), at(210, 100), 3, map)).toEqual({ cell: 50, offsetX: 10, offsetY: 0 });
        expect(gridFromBox(at(0, 0), at(5, 5), 3, map)).toBeNull();
    });
});
