import { describe, expect, it } from "vitest";

import type { MapGrid } from "../../maps/types/map";
import { gridFromBox, measurement, snapCentre, snapHalf, squaresBetween, type MapPoint } from "./grid";

const map = { width: 1000, height: 500 };
const grid: MapGrid = { cell: 50, offsetX: 10, offsetY: 0, visible: true, snap: true, distance: 5, unit: "ft", diagonals: "EQUAL" };
const at = (x: number, y: number) => ({ x: x / 1000, y: y / 500 });

function expectPlace(point: MapPoint, x: number, y: number) {
    expect(point.x * 1000).toBeCloseTo(x);
    expect(point.y * 500).toBeCloseTo(y);
}

describe("grid", () => {
    it("snaps odd sizes to the middle of a square and even sizes to a corner", () => {
        expectPlace(snapCentre(at(120, 60), 1, grid, map), 135, 75);
        expectPlace(snapCentre(at(120, 60), 2, grid, map), 110, 50);
    });

    it("keeps snapped points on the map", () => {
        expectPlace(snapCentre(at(1000, 500), 1, grid, map), 985, 475);
        expectPlace(snapHalf(at(3, 499), grid, map), 10, 500);
    });

    it("counts diagonals by the chosen rule", () => {
        const from = at(10, 0);
        const to = at(10 + 4 * 50, 3 * 50);
        expect(squaresBetween(from, to, grid, map)).toBeCloseTo(4);
        expect(squaresBetween(from, to, { ...grid, diagonals: "ALTERNATE" }, map)).toBeCloseTo(5);
        expect(squaresBetween(from, to, { ...grid, diagonals: "EXACT" }, map)).toBeCloseTo(5);
    });

    it("labels measurements, in whole squares when asked", () => {
        expect(measurement("RULER", at(0, 0), at(300, 0), grid, map, true)?.label).toBe("30 ft");
        expect(measurement("CIRCLE", at(200, 200), at(312, 200), grid, map, true)?.label).toBe("10 ft radius");
        expect(measurement("CONE", at(200, 200), at(312, 200), grid, map, false)?.label).toBe("11.2 ft cone");
        expect(measurement("CUBE", at(200, 200), at(100, 180), grid, map, true)).toEqual({
            path: "M200 200L100 200L100 100L200 100Z", label: "10 ft cube"
        });
    });

    it("draws nothing for a click", () => {
        expect(measurement("LINE", at(5, 5), at(5, 5), grid, map, true)).toBeNull();
        expect(measurement("LINE", at(5, 5), at(8, 5), grid, map, true)).toBeNull();
    });

    it("fits a grid to a box drawn over some squares", () => {
        expect(gridFromBox(at(360, 250), at(210, 100), 3, map)).toEqual({ cell: 50, offsetX: 10, offsetY: 0 });
        expect(gridFromBox(at(0, 0), at(5, 5), 3, map)).toBeNull();
    });
});
