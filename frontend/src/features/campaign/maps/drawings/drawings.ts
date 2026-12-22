import type { MapGrid } from "../types/map";
import type { MapPoint, MapSize } from "../../live/utils/grid";
import type { DrawingChange, DrawTool, MapDrawing } from "./drawing";

/** Colors that stand out on most maps, and tell people apart. */
export const DRAW_COLORS: { color: string; name: string }[] = [
    { color: "#ef4444", name: "Red" },
    { color: "#f97316", name: "Orange" },
    { color: "#facc15", name: "Yellow" },
    { color: "#22c55e", name: "Green" },
    { color: "#14b8a6", name: "Teal" },
    { color: "#38bdf8", name: "Sky blue" },
    { color: "#3b82f6", name: "Blue" },
    { color: "#a855f7", name: "Purple" },
    { color: "#ec4899", name: "Pink" },
    { color: "#92400e", name: "Brown" },
    { color: "#ffffff", name: "White" },
    { color: "#18181b", name: "Black" }
];

export const SIZE_NAMES = ["Fine", "Medium", "Thick", "Extra thick"];

const LINE_SIZES = [0.002, 0.004, 0.008, 0.016];
const TEXT_SIZES = [0.015, 0.024, 0.038, 0.06];
const ERASER_SIZES = [0.005, 0.012, 0.025, 0.05];

/** How thick the tool draws (the eraser: its radius), as a fraction of the map's width. */
export function sizeOf(tool: DrawTool, size: number): number {
    return tool === "TEXT" ? TEXT_SIZES[size] : tool === "ERASER" ? ERASER_SIZES[size] : tool === "MARKER" ? LINE_SIZES[size] * 4 : LINE_SIZES[size];
}

/** A steady color for someone who hasn't picked one. */
export function firstColor(username: string): string {
    let hash = 0;
    for (const char of username) {
        hash = (hash * 31 + char.charCodeAt(0)) | 0;
    }
    // Not the white and black at the end.
    return DRAW_COLORS[Math.abs(hash) % (DRAW_COLORS.length - 2)].color;
}

/** Whether light writing is easier to see around it than dark. */
export function isDark(color: string): boolean {
    const [r, g, b] = [1, 3, 5].map(at => parseInt(color.slice(at, at + 2), 16));
    return r * 0.299 + g * 0.587 + b * 0.114 < 90;
}

const clamp = (value: number) => Math.min(1, Math.max(0, value));

/** The nearest corner of the grid's squares, or their middle lines. */
export function snapPoint(point: MapPoint, grid: MapGrid, map: MapSize): MapPoint {
    const step = grid.cell / 2;
    const snap = (fraction: number, length: number, offset: number) => clamp((offset + Math.round((fraction * length - offset) / step) * step) / length);
    return { x: snap(point.x, map.width, grid.offsetX), y: snap(point.y, map.height, grid.offsetY) };
}

/** With Shift: lines go straight, across or at 45 degrees; rectangles become squares and ellipses circles. */
export function straighten(tool: DrawTool, from: MapPoint, to: MapPoint, map: MapSize): MapPoint {
    const dx = (to.x - from.x) * map.width;
    const dy = (to.y - from.y) * map.height;
    if (tool === "RECTANGLE" || tool === "ELLIPSE") {
        const side = Math.max(Math.abs(dx), Math.abs(dy));
        return { x: from.x + (dx < 0 ? -side : side) / map.width, y: from.y + (dy < 0 ? -side : side) / map.height };
    }
    const angle = Math.round(Math.atan2(dy, dx) / (Math.PI / 4)) * (Math.PI / 4);
    const length = Math.abs(dx * Math.cos(angle) + dy * Math.sin(angle));
    return { x: from.x + length * Math.cos(angle) / map.width, y: from.y + length * Math.sin(angle) / map.height };
}

const ELLIPSE_POINTS = 72;

/** The lines and the area of a dragged shape. The server knows no shapes, so that an eraser can cut anything. */
export function shapeOf(tool: DrawTool, from: MapPoint, to: MapPoint, map: MapSize, size: number, filled: boolean): { lines: number[][]; fill: number[][] } {
    const flat = (points: MapPoint[]) => points.flatMap(point => [clamp(point.x), clamp(point.y)]);
    if (tool === "LINE" || tool === "ARROW") {
        const lines = [flat([from, to])];
        if (tool === "ARROW") {
            const dx = (to.x - from.x) * map.width;
            const dy = (to.y - from.y) * map.height;
            const head = Math.min(size * map.width * 5, Math.hypot(dx, dy) * 0.5);
            const back = Math.atan2(dy, dx) + Math.PI;
            const barb = (turn: number) => ({ x: to.x + head * Math.cos(back + turn) / map.width, y: to.y + head * Math.sin(back + turn) / map.height });
            lines.push(flat([barb(0.5), to, barb(-0.5)]));
        }
        return { lines, fill: [] };
    }
    const corners = tool === "RECTANGLE"
        ? [from, { x: to.x, y: from.y }, to, { x: from.x, y: to.y }]
        : Array.from({ length: ELLIPSE_POINTS }, (_, i) => {
            const angle = i / ELLIPSE_POINTS * 2 * Math.PI;
            return {
                x: (from.x + to.x) / 2 + Math.cos(angle) * (to.x - from.x) / 2,
                y: (from.y + to.y) / 2 + Math.sin(angle) * (to.y - from.y) / 2
            };
        });
    return { lines: [flat([...corners, corners[0]])], fill: filled ? [flat(corners)] : [] };
}

/** Leaves out the points that a line without them would pass within the tolerance (in pixels of the map). */
export function simplify(points: MapPoint[], map: MapSize, tolerance: number): MapPoint[] {
    if (points.length < 3) {
        return points;
    }
    const keep = new Uint8Array(points.length);
    keep[0] = keep[points.length - 1] = 1;
    const open: [number, number][] = [[0, points.length - 1]];
    for (let part = open.pop(); part; part = open.pop()) {
        const [first, last] = part;
        const ax = points[first].x * map.width;
        const ay = points[first].y * map.height;
        const dx = points[last].x * map.width - ax;
        const dy = points[last].y * map.height - ay;
        const length = dx * dx + dy * dy;
        let farthest = -1;
        let distance = tolerance;
        for (let i = first + 1; i < last; i++) {
            const x = points[i].x * map.width - ax;
            const y = points[i].y * map.height - ay;
            const along = length === 0 ? 0 : Math.min(1, Math.max(0, (x * dx + y * dy) / length));
            const off = Math.hypot(x - along * dx, y - along * dy);
            if (off > distance) {
                distance = off;
                farthest = i;
            }
        }
        if (farthest > 0) {
            keep[farthest] = 1;
            open.push([first, farthest], [farthest, last]);
        }
    }
    return points.filter((_, i) => keep[i]);
}

/** Lines as an SVG path in pixels of the map. */
export function linePath(lines: number[][], map: MapSize, closed = false): string {
    return lines.map(line => {
        const points: string[] = [];
        for (let i = 0; i < line.length; i += 2) {
            points.push(`${+(line[i] * map.width).toFixed(1)} ${+(line[i + 1] * map.height).toFixed(1)}`);
        }
        // Twice the same point draws a dot.
        return `M${(points.length === 1 ? [points[0], points[0]] : points).join("L")}${closed ? "Z" : ""}`;
    }).join("");
}

/** The drawings on screen, and which are gone: an older copy of one may still arrive. */
export interface DrawingBoard {
    drawings: MapDrawing[];
    gone: Record<string, number>;
}

export function applyChange(board: DrawingBoard, change: Pick<DrawingChange, "drawings" | "removed">): DrawingBoard {
    const byId = new Map(board.drawings.map(drawing => [drawing.id, drawing]));
    const gone = { ...board.gone };
    for (const { id, version } of change.removed) {
        if (version >= (byId.get(id)?.version ?? 0)) {
            byId.delete(id);
            gone[id] = Math.max(version, gone[id] ?? 0);
        }
    }
    for (const drawing of change.drawings) {
        if (drawing.version >= (byId.get(drawing.id)?.version ?? gone[drawing.id] ?? 0)) {
            byId.set(drawing.id, drawing);
            delete gone[drawing.id];
        }
    }
    return { drawings: [...byId.values()], gone };
}

/** Who has something on the map, in which colors (the newest first). */
export interface Artist {
    /** Missing for people whose account is gone. */
    username?: string;
    name: string;
    colors: string[];
    count: number;
}

export function artistsOf(drawings: MapDrawing[]): Artist[] {
    const artists = new Map<string, Artist>();
    for (const drawing of drawings) {
        const artist = artists.get(drawing.username ?? "") ?? { username: drawing.username, name: drawing.name ?? "Someone who left", colors: [], count: 0 };
        artist.count++;
        artist.colors = [drawing.color, ...artist.colors.filter(color => color !== drawing.color)];
        artists.set(drawing.username ?? "", artist);
    }
    return [...artists.values()].sort((a, b) => a.name.localeCompare(b.name));
}
