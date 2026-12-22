import { describe, expect, it } from "vitest";

import type { DiceRoll } from "../campaign/live/types/live";
import { dieAt, MAX_THROWN, THROW_MS, throwDice } from "./diceThrow";
import { apply, cross, dot, solidDice, type Matrix, type Vec } from "./solids";

const roll = (sides: number, ...values: number[]) =>
    ({ terms: [{ type: "dice", sign: 1, sides, dice: values.map(value => ({ value, kept: true })) }] }) as unknown as DiceRoll;

/** What a player reads on a die that lies like this: on a d4 at the corner on top, else on the side on top. */
function read(die: ReturnType<typeof solidDice>[number], turned: Matrix): string {
    const labels = die.solid.faces.flatMap(face => face.labels.map(label => ({ ...label, normal: face.normal })));
    const height = (vector: Vec) => apply(turned, vector)[2];
    return labels.reduce((best, label) => (die.sides === 4 ? height(label.at) > height(best.at) : height(label.normal) > height(best.normal)) ? label : best).text;
}

describe("solidDice", () => {
    it("has the right number of sides, each with a number of its own", () => {
        for (const [sides, corners] of [[6, 8], [8, 6], [10, 12], [12, 20], [20, 12]]) {
            const { solid } = solidDice(sides, 1)[0];
            expect(solid.points).toHaveLength(corners);
            expect(solid.faces).toHaveLength(sides);
            expect(new Set(solid.faces.map(face => face.labels[0].text)).size).toBe(sides);
        }
        expect(solidDice(4, 1)[0].solid.faces.map(face => face.labels.length)).toEqual([3, 3, 3, 3]);
    });

    it("adds up on opposite sides, as real dice do", () => {
        const { faces } = solidDice(20, 1)[0].solid;
        for (const face of faces) {
            const opposite = faces.find(other => dot(other.normal, face.normal) < -0.999)!;
            expect(Number(face.labels[0].text) + Number(opposite.labels[0].text)).toBe(21);
        }
    });
});

describe("throwDice", () => {
    it("lands every die on what was rolled, upright and flat on the ground", () => {
        for (const sides of [2, 3, 4, 6, 8, 10, 12, 20]) {
            for (let value = 1; value <= sides; value++) {
                const die = throwDice("a", [roll(sides, value)], 0, 0)!.dice[0];
                const { turned, x, y, z } = dieAt(die, THROW_MS);
                expect(read(die, turned), `d${sides}`).toBe(String(value));
                expect([x, y]).toEqual([die.end.x, die.end.y]);
                const heights = die.solid.points.map(point => apply(turned, point)[2] + z);
                expect(Math.min(...heights)).toBeCloseTo(0);
                expect(heights.filter(height => height < 1e-6).length).toBeGreaterThanOrEqual(3);
                if (sides !== 4) {
                    const label = die.solid.faces.flatMap(face => face.labels.map(l => ({ ...l, normal: face.normal }))).find(l => l.text === String(value))!;
                    expect(apply(turned, label.up)[1]).toBeGreaterThan(0.9);
                    // Not mirrored: its right side is on the right.
                    expect(apply(turned, cross(label.up, label.normal))[0]).toBeGreaterThan(0.9);
                }
            }
        }
    });

    it("shows a d100 with two dice", () => {
        const texts = (value: number) => throwDice("a", [roll(100, value)], 0, 0)!.dice.map(die => read(die, dieAt(die, THROW_MS).turned));
        expect(texts(47)).toEqual(["40", "7"]);
        expect(texts(100)).toEqual(["00", "0"]);
        expect(texts(5)).toEqual(["00", "5"]);
    });

    it("comes from far away, and never goes through the ground", () => {
        const die = throwDice("a", [roll(20, 7)], 0, 0)!.dice[0];
        expect(Math.hypot(dieAt(die, 0).x, dieAt(die, 0).y)).toBeGreaterThan(10);
        for (let ms = 0; ms <= THROW_MS; ms += 50) {
            const { turned, z } = dieAt(die, ms);
            expect(Math.min(...die.solid.points.map(point => apply(turned, point)[2] + z))).toBeGreaterThan(-1e-6);
        }
    });

    it("leaves out rolls without dice and with too many", () => {
        expect(throwDice("a", [roll(6)], 0, 0)).toBeNull();
        expect(throwDice("a", [roll(6, ...new Array<number>(MAX_THROWN + 1).fill(3))], 0, 0)).toBeNull();
    });
});
