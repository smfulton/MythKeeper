import type { DiceStyle } from "./skin";

export type Colour = readonly [number, number, number];

export const colourOf = (hex: string): Colour => [1, 3, 5].map(at => parseInt(hex.slice(at, at + 2), 16)) as unknown as Colour;
export const blend = (from: Colour, to: Colour, part: number) => from.map((value, i) => value + (to[i] - value) * part) as unknown as Colour;

/** How bright it looks, from 0 to 1. */
export const brightness = ([r, g, b]: Colour) => (0.299 * r + 0.587 * g + 0.114 * b) / 255;

const BLACK: Colour = [0, 0, 0];
const WHITE: Colour = [255, 255, 255];
const SIZE = 256;

/** The same number for the same place, every time. */
function chance(x: number, y: number): number {
    let mixed = Math.imul(x, 374761393) + Math.imul(y, 668265263);
    mixed = Math.imul(mixed ^ (mixed >>> 13), 1274126177);
    return ((mixed ^ (mixed >>> 16)) >>> 0) / 4294967296;
}

/** Soft random hills, from 0 to 1. */
function hills(x: number, y: number): number {
    const left = Math.floor(x), top = Math.floor(y);
    const ease = (part: number) => part * part * (3 - 2 * part);
    const across = ease(x - left), down = ease(y - top);
    const row = (at: number) => chance(left, at) + (chance(left + 1, at) - chance(left, at)) * across;
    return row(top) + (row(top + 1) - row(top)) * down;
}

/** Hills with smaller hills on them. */
const rough = (x: number, y: number) =>
    hills(x, y) * 0.53 + hills(x * 2 + 31, y * 2 + 17) * 0.27 + hills(x * 4 + 57, y * 4 + 71) * 0.13 + hills(x * 8 + 5, y * 8 + 93) * 0.07;

/** 1 along winding lines, 0 away from them. */
const veins = (x: number, y: number, sharp: number) => Math.max(0, 1 - Math.abs(rough(x, y) - 0.5) * sharp);

/** The colour at a place from 0 to 1 across. Null for what has no pattern. */
export function pattern(style: DiceStyle, colour: Colour): ((x: number, y: number) => Colour) | null {
    switch (style) {
        case "MARBLE": {
            // Light veins in dark stone, dark ones in light stone.
            const vein = blend(colour, brightness(colour) > 0.6 ? BLACK : WHITE, 0.6);
            const cloud = blend(colour, BLACK, 0.3);
            return (x, y) => blend(blend(colour, cloud, rough(x * 3 + 40, y * 3)), vein,
                Math.min(1, veins(x * 3, y * 3, 16) * 0.9 + veins(x * 6 + 9, y * 6, 22) * 0.35));
        }
        case "METAL":
            return (x, y) => {
                // Fine scratches, and wide reflections of a room.
                const scratches = (hills(x * 6, y * 190) - 0.5) * 0.16;
                const room = Math.sin((x * 0.8 + y) * 11 + rough(x * 2, y * 2) * 3) * 0.5 + 0.5 + scratches;
                return room > 0.5 ? blend(colour, WHITE, Math.min(1, (room - 0.5) * 1.15)) : blend(colour, BLACK, Math.min(1, (0.5 - room) * 0.75));
            };
        case "GALAXY": {
            const night = blend(colour, [6, 6, 24], 0.88);
            // A neighbour of the colour, for clouds that are not all the same.
            const other: Colour = [colour[2], colour[0], colour[1]];
            return (x, y) => {
                const cloud = Math.max(0, rough(x * 3.5, y * 3.5) - 0.42) * 2.6;
                const sky = blend(blend(night, colour, Math.min(0.95, cloud)), other, Math.max(0, rough(x * 4 + 80, y * 4 + 20) - 0.48) * 1.7);
                const column = Math.floor(x * 26), row = Math.floor(y * 26);
                if (chance(column + 900, row) < 0.8) {
                    return sky;
                }
                const near = Math.hypot(x * 26 - column - 0.2 - chance(column, row + 300) * 0.6, y * 26 - row - 0.2 - chance(column, row + 600) * 0.6);
                return blend(sky, WHITE, Math.max(0, 1 - near / (0.08 + chance(column + 40, row + 40) * 0.2)));
            };
        }
        case "EMBER": {
            const rock = blend(colour, [22, 18, 18], 0.9);
            const hot = blend(colour, [255, 255, 200], 0.6);
            return (x, y) => {
                const crack = veins(x * 4, y * 4, 9);
                const stone = blend(rock, BLACK, rough(x * 14, y * 14) * 0.6);
                return crack > 0.7 ? blend(colour, hot, (crack - 0.7) / 0.3) : blend(stone, colour, crack * crack * 1.6);
            };
        }
        default:
            return null;
    }
}

const painted = new Map<string, HTMLCanvasElement | null>();
/** A table of people trying colours in Settings shouldn't keep every one. */
const MAX_KEPT = 24;

/** The pattern as a picture, painted once per look. */
export function textureOf(style: DiceStyle, hex: string): HTMLCanvasElement | null {
    const key = style + hex;
    const known = painted.get(key);
    if (known !== undefined) {
        return known;
    }
    const at = pattern(style, colourOf(hex));
    let canvas: HTMLCanvasElement | null = null;
    if (at) {
        canvas = document.createElement("canvas");
        canvas.width = canvas.height = SIZE;
        const context = canvas.getContext("2d")!;
        const image = context.createImageData(SIZE, SIZE);
        for (let y = 0; y < SIZE; y++) {
            for (let x = 0; x < SIZE; x++) {
                image.data.set([...at(x / SIZE, y / SIZE), 255], (y * SIZE + x) * 4);
            }
        }
        context.putImageData(image, 0, 0);
    }
    if (painted.size >= MAX_KEPT) {
        painted.delete(painted.keys().next().value!);
    }
    painted.set(key, canvas);
    return canvas;
}
