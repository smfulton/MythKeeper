import type { DiceRoll } from "../campaign/live/types/live";
import { DEFAULT_SKIN, type DiceSkin } from "./skin";
import { apply, cross, multiply, solidDice, turn, unit, type Matrix, type SolidDie, type Vec } from "./solids";

/** With more dice than this only the numbers show. */
export const MAX_THROWN = 20;

/** At the same time; the results of any more show at once. */
export const MAX_THROWS = 3;

/** From the hand to lying still, at the latest. */
export const THROW_MS = 2_000;
/** How long the dice then lie there. */
export const REST_MS = 2_600;
export const FADE_MS = 500;

export interface ThrownDie extends SolidDie {
    /** Where it ends, from the middle of the throw, in radii of a die. */
    end: { x: number; y: number };
    /** Lying still, as it shows its number. */
    lying: Matrix;
    /** Which way it rolls. */
    heading: number;
    /** How far, in radii. */
    distance: number;
    /** A turn about its upright axis on the way. */
    spin: number;
    delay: number;
    duration: number;
    bounce: number;
    kept: boolean;
    highlight: "crit" | "fumble" | null;
}

export interface DiceThrow {
    key: string;
    startedAt: number;
    /** Throws at the same time get a place each. */
    place: number;
    dice: ThrownDie[];
    skin: DiceSkin;
}

interface Look {
    skin?: DiceSkin | null;
    /** All next to each other. */
    oneRow?: boolean;
    random?: () => number;
}

const Z: Vec = [0, 0, 1];

/** Turns a solid so that {@code top} points at the viewer and {@code up} to the top of the screen, but for {@code askew}. */
function lyingWith(top: Vec, up: Vec, askew: number): Matrix {
    // Its rows are where x, y and z come from.
    return multiply(turn(Z, askew), [unit(cross(up, top)), up, top]);
}

/** The dice of all rolls of a message in one throw; null when they are too many to look at. */
export function throwDice(key: string, rolls: DiceRoll[], place: number, startedAt: number, look: Look = {}): DiceThrow | null {
    const found = rolls.flatMap(roll => roll.terms.flatMap(term => (term.dice ?? []).flatMap(die =>
        solidDice(term.sides ?? 0, die.value).map(solid => ({
            ...solid,
            kept: die.kept,
            highlight: term.sides !== 20 || !die.kept ? null : die.value === 20 ? "crit" as const : die.value === 1 ? "fumble" as const : null
        })))));
    if (found.length === 0 || found.length > MAX_THROWN) {
        return null;
    }
    const { skin, oneRow = false, random = Math.random } = look;
    const between = (from: number, to: number) => from + random() * (to - from);
    // From one side, a little up or down: they all come out of the same hand.
    const heading = (random() < 0.5 ? 0 : Math.PI) + between(-0.45, 0.45);
    const columns = oneRow ? found.length : Math.ceil(Math.sqrt(found.length * 1.7));
    const rows = Math.ceil(found.length / columns);
    return {
        key, startedAt, place,
        skin: skin ?? DEFAULT_SKIN,
        dice: found.map((die, index): ThrownDie => {
            const row = Math.floor(index / columns);
            const inRow = row === rows - 1 ? found.length - row * columns : columns;
            const { top, up } = die.solid.shows.get(die.text)!;
            return {
                ...die,
                end: {
                    x: (index % columns - (inRow - 1) / 2) * 2.7 + between(-0.2, 0.2),
                    y: ((rows - 1) / 2 - row) * 2.7 + between(-0.2, 0.2)
                },
                lying: lyingWith(top, up, between(-0.3, 0.3)),
                heading: heading + between(-0.04, 0.04),
                distance: between(13, 17),
                spin: between(-2.5, 2.5),
                delay: between(0, 220),
                duration: between(1_350, THROW_MS - 220),
                bounce: between(1.6, 2.6)
            };
        })
    };
}

/** Falls over an edge quickly, and lies longer on each side. */
const topple = (part: number) => part * part * part * (part * (part * 6 - 15) + 10);

/** When it hits the ground, as parts of the way in time; each bounce is lower. */
const HITS = [0, 0.22, 0.4, 0.53];

/** Where a die is, {@code ms} after the throw. The middle of a die at {@code z} stands exactly on the ground. */
export function dieAt(die: ThrownDie, ms: number): { x: number; y: number; z: number; turned: Matrix } {
    const time = Math.min(1, Math.max(0, (ms - die.delay) / die.duration));
    // The ground slows it evenly.
    const left = (1 - time) * (1 - time);
    const way = die.distance * left;
    const steps = way / die.solid.step;
    // The slower it is, the more it lies on a side and falls to the next.
    const slow = Math.max(0, 1 - left * 3);
    const angle = die.solid.step * (steps + slow * (Math.floor(steps) + topple(steps % 1) - steps));

    const direction: Vec = [Math.cos(die.heading), Math.sin(die.heading), 0];
    const rolled = multiply(turn(cross(Z, direction), -angle), multiply(turn(Z, die.spin * left), die.lying));

    let z = -Math.min(...die.solid.points.map(point => apply(rolled, point)[2]));
    for (let i = 1; i < HITS.length; i++) {
        if (time < HITS[i]) {
            const part = (time - HITS[i - 1]) / (HITS[i] - HITS[i - 1]);
            z += die.bounce / (i * i) * 4 * part * (1 - part);
            break;
        }
    }
    // As far as it has turned, so that it rolls and doesn't slide.
    return { x: die.end.x - direction[0] * angle, y: die.end.y - direction[1] * angle, z, turned: rolled };
}
