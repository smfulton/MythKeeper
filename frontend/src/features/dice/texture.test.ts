import { describe, expect, it } from "vitest";

import { PRESETS, STYLES } from "./skin";
import { brightness, colourOf, pattern, type Colour } from "./texture";

const places = Array.from({ length: 400 }, (_, i): [number, number] => [(i % 20) / 20, Math.floor(i / 20) / 20]);
const average = (colours: Colour[]) => brightness(colours.reduce((a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]]).map(sum => sum / colours.length) as unknown as Colour);

describe("pattern", () => {
    it("reads colours", () => {
        expect(colourOf("#ff8000")).toEqual([255, 128, 0]);
        expect(brightness([255, 255, 255])).toBeCloseTo(1);
    });

    it("varies, stays a colour, and is the same every time", () => {
        for (const { value } of STYLES.filter(style => !["SOLID", "GEM"].includes(style.value))) {
            const colours = places.map(([x, y]) => pattern(value, [160, 60, 255])!(x, y));
            expect(new Set(colours.map(String)).size, value).toBeGreaterThan(100);
            expect(colours.flat().every(part => part >= 0 && part <= 255), value).toBe(true);
            expect(places.map(([x, y]) => pattern(value, [160, 60, 255])!(x, y))).toEqual(colours);
        }
        expect(pattern("SOLID", [1, 2, 3])).toBeNull();
    });
});

describe("PRESETS", () => {
    it("can all be read: the numbers stand out", () => {
        for (const { name, skin } of PRESETS) {
            const at = pattern(skin.style, colourOf(skin.color));
            const body = average(at ? places.map(([x, y]) => at(x, y)) : [colourOf(skin.color)]);
            expect(Math.abs(body - brightness(colourOf(skin.numbers))), name).toBeGreaterThan(0.3);
        }
    });

    it("uses every style, and each name once", () => {
        expect(new Set(PRESETS.map(preset => preset.skin.style)).size).toBe(STYLES.length);
        expect(new Set(PRESETS.map(preset => preset.name)).size).toBe(PRESETS.length);
    });
});
