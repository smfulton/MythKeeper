import type { MapFog, MapGrid } from "../../maps/types/map";
import type { MapPoint, MapSize } from "./grid";

/** The newer of two copies of a map's fog: the answer to a change and its live event arrive in any order. */
export function newerFog(current: MapFog, incoming: MapFog): MapFog {
    return incoming.version >= current.version ? incoming : current;
}

/** The cells players see, one entry each, row by row (1 = revealed). See FogMask on the server. */
export function revealedCells(fog: MapFog): Uint8Array {
    const cells = new Uint8Array(fog.cols * fog.rows);
    if (!fog.enabled) {
        return cells.fill(1);
    }
    const bytes = atob(fog.revealed ?? "");
    for (let i = 0; i < cells.length && i >> 3 < bytes.length; i++) {
        cells[i] = (bytes.charCodeAt(i >> 3) >> (i & 7)) & 1;
    }
    return cells;
}

/** The two corners of a dragged rectangle; with a grid that snaps, it covers every square it touches. */
export function fogRectangle(from: MapPoint, to: MapPoint, grid: MapGrid | null, map: MapSize): [MapPoint, MapPoint] {
    const side = (a: number, b: number, offset: number, length: number): [number, number] => {
        const low = Math.min(a, b);
        const high = Math.max(a, b);
        if (!grid?.snap) {
            return [low, high];
        }
        const line = (fraction: number, round: (value: number) => number) => round((fraction * length - offset) / grid.cell);
        const first = line(low, Math.floor);
        // A drag that ends exactly on a line doesn't touch the square after it.
        const last = Math.max(first + 1, line(high, Math.ceil));
        const place = (count: number) => Math.min(1, Math.max(0, (offset + count * grid.cell) / length));
        return [place(first), place(last)];
    };
    const [left, right] = side(from.x, to.x, grid?.offsetX ?? 0, map.width);
    const [top, bottom] = side(from.y, to.y, grid?.offsetY ?? 0, map.height);
    return [{ x: left, y: top }, { x: right, y: bottom }];
}

/** The server takes at most this many points per stroke. */
export const MAX_STROKE_POINTS = 500;

/** A long stroke with points left out evenly, always keeping both ends. */
export function thinStroke(points: MapPoint[], max = MAX_STROKE_POINTS): MapPoint[] {
    if (points.length <= max) {
        return points;
    }
    return Array.from({ length: max }, (_, i) => points[Math.round(i * (points.length - 1) / (max - 1))]);
}
