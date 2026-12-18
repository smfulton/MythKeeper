import type { MapGrid } from "../../maps/types/map";
import type { MeasureShape } from "../types/live";

/** A point in fractions (0..1) of the map. */
export interface MapPoint {
    x: number;
    y: number;
}

export interface MapSize {
    width: number;
    height: number;
}

/**
 * How many of this grid's squares a token covers along each side. Token sizes count 5 ft squares, so
 * a size 1 token covers half of a 10 ft square. With a unit we don't know, a square is one size 1 token.
 */
export function gridSquares(size: number, grid: MapGrid): number {
    const unit = grid.unit.trim().toLowerCase();
    const usual = /^(ft|foot|feet|')\.?$/.test(unit) ? 5 : /^(m|met(er|re)s?)\.?$/.test(unit) ? 1.5 : null;
    return usual == null ? size : size * usual / grid.distance;
}

/** Where centres go, in squares: every `step`, starting `first` from a square's corner. */
function centres(squares: number): { step: number; first: number } {
    if (squares < 1) {
        // As many side by side as fit in one square.
        const fit = Math.floor(1 / squares + 1e-6);
        return { step: 1 / fit, first: 1 / fit / 2 };
    }
    const taken = Math.ceil(squares * 2 - 1e-6) / 2;
    return taken % 1 !== 0 ? { step: 0.5, first: 0.25 } : { step: 1, first: taken % 2 === 1 ? 0.5 : 0 };
}

/**
 * The nearest centre for a token of this size (see gridSquares): the middle of a square when it covers an
 * odd number, a corner when even, its part of a square when smaller, and half squares in between.
 */
export function snapCentre(point: MapPoint, size: number, grid: MapGrid, map: MapSize): MapPoint {
    const place = centres(gridSquares(size, grid));
    const step = place.step * grid.cell;
    const half = place.first * grid.cell;
    const snap = (fraction: number, length: number, offset: number) => {
        const first = offset + half;
        let place = first + Math.round((fraction * length - first) / step) * step;
        // Stay on the map, unless the map is smaller than a square.
        if (place < 0) {
            place += step;
        } else if (place > length) {
            place -= step;
        }
        return Math.min(1, Math.max(0, place / length));
    };
    return { x: snap(point.x, map.width, grid.offsetX), y: snap(point.y, map.height, grid.offsetY) };
}

/**
 * Where a token goes when it changes to this size: the nearest fitting place. Between odd and even
 * sizes several are equally near; even ones take the corner after the point and odd ones the
 * square before it, so a token that fills whole squares ends where it began when it shrinks back.
 */
export function snapResized(point: MapPoint, size: number, grid: MapGrid, map: MapSize): MapPoint {
    const lean = (centres(gridSquares(size, grid)).first === 0 ? 0.01 : -0.01) * grid.cell;
    return snapCentre({ x: point.x + lean / map.width, y: point.y + lean / map.height }, size, grid, map);
}

/** Squares between two points by the grid's rule for diagonals. */
export function squaresBetween(from: MapPoint, to: MapPoint, grid: MapGrid, map: MapSize): number {
    const dx = Math.abs(to.x - from.x) * map.width / grid.cell;
    const dy = Math.abs(to.y - from.y) * map.height / grid.cell;
    if (grid.diagonals === "EXACT") {
        return Math.hypot(dx, dy);
    }
    const long = Math.max(dx, dy);
    return grid.diagonals === "EQUAL" ? long : long + Math.floor(Math.min(dx, dy) / 2 + 1e-6);
}

/** "30 ft", at most one decimal. */
export function formatDistance(squares: number, grid: MapGrid): string {
    return `${Math.round(squares * grid.distance * 10) / 10} ${grid.unit}`;
}

/**
 * Moves the end of a drag so that it measures whole squares: 15 ft rather than 14.8 ft. The
 * start stays where it is. Rounds down if rounding up would leave the map.
 */
export function wholeSquares(shape: MeasureShape, from: MapPoint, to: MapPoint, grid: MapGrid, map: MapSize): MapPoint {
    const dx = Math.abs(to.x - from.x) * map.width / grid.cell;
    const dy = Math.abs(to.y - from.y) * map.height / grid.cell;
    const longestSide = shape === "CUBE" || (shape === "RULER" && grid.diagonals !== "EXACT");
    const squares = longestSide ? Math.max(dx, dy) : Math.hypot(dx, dy);
    if (squares === 0) {
        return to;
    }
    const end = (whole: number) => ({
        x: from.x + (to.x - from.x) * whole / squares,
        y: from.y + (to.y - from.y) * whole / squares
    });
    const rounded = end(Math.round(squares));
    const onMap = rounded.x >= 0 && rounded.x <= 1 && rounded.y >= 0 && rounded.y <= 1;
    return onMap ? rounded : end(Math.floor(squares));
}

/** A drawn measurement in map pixels: an SVG path and its label. */
export interface Measurement {
    path: string;
    label: string;
}

/**
 * What to draw for a drag from one point to another; null when it has no length. Areas start at
 * the first point and use the real distance. A cone is as wide at its end as it is long; a line
 * is one square wide; a cube has its corner at the start.
 */
export function measurement(shape: MeasureShape, from: MapPoint, to: MapPoint, grid: MapGrid, map: MapSize): Measurement | null {
    const x = from.x * map.width;
    const y = from.y * map.height;
    const dx = to.x * map.width - x;
    const dy = to.y * map.height - y;
    const drawn = Math.hypot(dx, dy);
    if (drawn < 1e-6) {
        return null;
    }
    if (shape === "RULER") {
        return { path: `M${x} ${y}L${x + dx} ${y + dy}`, label: formatDistance(squaresBetween(from, to, grid, map), grid) };
    }

    const length = shape === "CUBE" ? Math.max(Math.abs(dx), Math.abs(dy)) : drawn;
    const distance = formatDistance(length / grid.cell, grid);
    const ux = dx / drawn;
    const uy = dy / drawn;
    const polygon = (points: [number, number][]) => `M${points.map(([px, py]) => `${px} ${py}`).join("L")}Z`;

    if (shape === "CIRCLE") {
        return {
            path: `M${x - length} ${y}a${length} ${length} 0 1 0 ${2 * length} 0a${length} ${length} 0 1 0 ${-2 * length} 0Z`,
            label: `${distance} radius`
        };
    }
    if (shape === "CUBE") {
        const ex = x + (dx < 0 ? -length : length);
        const ey = y + (dy < 0 ? -length : length);
        return { path: polygon([[x, y], [ex, y], [ex, ey], [x, ey]]), label: `${distance} cube` };
    }
    const ex = x + ux * length;
    const ey = y + uy * length;
    if (shape === "CONE") {
        const half = length / 2;
        return { path: polygon([[x, y], [ex - uy * half, ey + ux * half], [ex + uy * half, ey - ux * half]]), label: `${distance} cone` };
    }
    const half = grid.cell / 2;
    return {
        path: polygon([
            [x - uy * half, y + ux * half], [ex - uy * half, ey + ux * half],
            [ex + uy * half, ey - ux * half], [x + uy * half, y - ux * half]
        ]),
        label: `${distance} line`
    };
}

/** The grid that fits a box drawn over `count` × `count` squares of the picture's own grid. */
export function gridFromBox(a: MapPoint, b: MapPoint, count: number, map: MapSize): { cell: number; offsetX: number; offsetY: number } | null {
    const width = Math.abs(a.x - b.x) * map.width;
    const height = Math.abs(a.y - b.y) * map.height;
    const cell = Math.round((width + height) / 2 / count * 100) / 100;
    if (!(cell >= 8 && cell <= 2048)) {
        return null;
    }
    const offset = (value: number) => Math.round(value % cell * 100) / 100;
    return { cell, offsetX: offset(Math.min(a.x, b.x) * map.width), offsetY: offset(Math.min(a.y, b.y) * map.height) };
}
