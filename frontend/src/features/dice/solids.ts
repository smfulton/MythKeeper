/** The shapes of real dice, with a number on every face. Right-handed: x right, y up, z towards the viewer. */

export type Vec = readonly [number, number, number];
/** Three rows. */
export type Matrix = readonly [Vec, Vec, Vec];

export interface FaceLabel {
    text: string;
    at: Vec;
    /** Where the top of the text points; its right side is {@code up × normal}. */
    up: Vec;
    size: number;
}

export interface Face {
    /** Counter-clockwise from outside. */
    points: Vec[];
    normal: Vec;
    labels: FaceLabel[];
}

export interface Solid {
    points: Vec[];
    faces: Face[];
    /** What must point up, and what then points to the top of the screen, to show each text. */
    shows: Map<string, { top: Vec; up: Vec }>;
    /** Turning about this much takes it from one side to the next. */
    step: number;
}

export const add = (a: Vec, b: Vec): Vec => [a[0] + b[0], a[1] + b[1], a[2] + b[2]];
export const scale = (a: Vec, k: number): Vec => [a[0] * k, a[1] * k, a[2] * k];
export const dot = (a: Vec, b: Vec): number => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
export const cross = (a: Vec, b: Vec): Vec => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
export const unit = (a: Vec): Vec => scale(a, 1 / Math.hypot(...a));
const minus = (a: Vec, b: Vec): Vec => add(a, scale(b, -1));
const middle = (points: Vec[]): Vec => scale(points.reduce(add), 1 / points.length);

export const apply = (m: Matrix, v: Vec): Vec => [dot(m[0], v), dot(m[1], v), dot(m[2], v)];

export function multiply(a: Matrix, b: Matrix): Matrix {
    const columns = [0, 1, 2].map((c): Vec => [b[0][c], b[1][c], b[2][c]]);
    const row = (r: Vec): Vec => [dot(r, columns[0]), dot(r, columns[1]), dot(r, columns[2])];
    return [row(a[0]), row(a[1]), row(a[2])];
}

/** A turn about a unit axis. */
export function turn([x, y, z]: Vec, angle: number): Matrix {
    const c = Math.cos(angle), s = Math.sin(angle), k = 1 - c;
    return [
        [c + x * x * k, x * y * k - z * s, x * z * k + y * s],
        [y * x * k + z * s, c + y * y * k, y * z * k - x * s],
        [z * x * k - y * s, z * y * k + x * s, c + z * z * k]
    ];
}

const SAME = 1e-6;

/** The sides of a convex solid: every plane through its corners that has all of them on one side. */
function facesOf(points: Vec[]): { points: Vec[]; normal: Vec }[] {
    const faces: { points: Vec[]; normal: Vec }[] = [];
    for (let i = 0; i < points.length; i++) {
        for (let j = i + 1; j < points.length; j++) {
            for (let k = j + 1; k < points.length; k++) {
                let normal = cross(minus(points[j], points[i]), minus(points[k], points[i]));
                if (Math.hypot(...normal) < SAME) {
                    continue;
                }
                normal = unit(normal);
                if (dot(normal, points[i]) < 0) {
                    normal = scale(normal, -1);
                }
                const height = dot(normal, points[i]);
                if (points.some(point => dot(normal, point) > height + SAME) || faces.some(face => dot(face.normal, normal) > 1 - SAME)) {
                    continue;
                }
                const own = points.filter(point => dot(normal, point) > height - SAME);
                const centre = middle(own);
                const right = unit(minus(own[0], centre));
                const up = cross(normal, right);
                const angle = (point: Vec) => Math.atan2(dot(minus(point, centre), up), dot(minus(point, centre), right));
                faces.push({ points: own.sort((a, b) => angle(a) - angle(b)), normal });
            }
        }
    }
    return faces;
}

const PHI = (1 + Math.sqrt(5)) / 2;
const SIGNS = [1, -1];

/** (0, ±a, ±b) and what turning the axes round makes of it. */
const cyclic = (a: number, b: number): Vec[] => SIGNS.flatMap(s => SIGNS.flatMap((t): Vec[] =>
    [[0, s * a, t * b], [s * a, t * b, 0], [t * b, 0, s * a]]));

const cube: Vec[] = SIGNS.flatMap(x => SIGNS.flatMap(y => SIGNS.map((z): Vec => [x, y, z])));

/** Ten kites round two poles. This height of the corners makes each of them flat. */
const kites = (): Vec[] => {
    const dip = (1 - Math.cos(Math.PI / 5)) / (1 + Math.cos(Math.PI / 5));
    return [[0, 0, 1], [0, 0, -1], ...Array.from({ length: 10 }, (_, i): Vec =>
        [Math.cos(i * Math.PI / 5), Math.sin(i * Math.PI / 5), i % 2 ? dip : -dip])];
};

const COIN_EDGES = 28;
const coin = (): Vec[] => Array.from({ length: COIN_EDGES * 2 }, (_, i): Vec =>
    [Math.cos(i * Math.PI * 2 / COIN_EDGES), Math.sin(i * Math.PI * 2 / COIN_EDGES), i < COIN_EDGES ? 0.1 : -0.1]);

/** Corners, how large it is next to the others, and the turn from side to side. */
const SHAPES: Record<number, { points: Vec[]; radius: number; step: number }> = {
    4: { points: [[1, 1, 1], [1, -1, -1], [-1, 1, -1], [-1, -1, 1]], radius: 1.2, step: 1.91 },
    6: { points: cube, radius: 1.15, step: Math.PI / 2 },
    8: { points: SIGNS.flatMap((s): Vec[] => [[s, 0, 0], [0, s, 0], [0, 0, s]]), radius: 1.1, step: 1.23 },
    10: { points: kites(), radius: 1.1, step: 1.1 },
    12: { points: [...cube, ...cyclic(1 / PHI, PHI)], radius: 1.1, step: 1.11 },
    20: { points: cyclic(1, PHI), radius: 1.15, step: 0.73 }
};

/** Numbers that can be mistaken for each other upside down get a line under them, on dice that have both. */
export const isMarked = (text: string, sides: number) => sides > 8 && (text === "6" || text === "9");

/** Low and high numbers on opposite sides, as on real dice, and next to each other not in order. */
function numbered(normals: Vec[], texts: string[]): string[] {
    const found: string[] = new Array(normals.length);
    const low = Array.from({ length: texts.length / 2 }, (_, i) => i);
    let next = 0;
    normals.forEach((normal, index) => {
        if (found[index] == null) {
            const value = low[(next++ * 7) % low.length] ?? 0;
            const opposite = normals.findIndex(other => dot(other, normal) < SAME - 1);
            const high = next % 2 === 0;
            found[index] = texts[high ? texts.length - 1 - value : value];
            found[opposite] = texts[high ? value : texts.length - 1 - value];
        }
    });
    return found;
}

function build(sides: number, texts: string[]): Solid {
    const shape = SHAPES[sides];
    const points = shape.points.map(point => scale(point, shape.radius / Math.hypot(...shape.points[0])));
    const plain = facesOf(points);
    const shows: Solid["shows"] = new Map();

    if (sides === 4) {
        // Read at the corner that points up: each side has the number of each of its corners.
        const text = (corner: Vec) => texts[points.indexOf(corner)];
        const faces = plain.map((face): Face => {
            const centre = middle(face.points);
            return {
                ...face,
                labels: face.points.map(corner => ({
                    text: text(corner), at: add(centre, scale(minus(corner, centre), 0.45)), up: unit(minus(corner, centre)), size: 0.5
                }))
            };
        });
        for (const corner of points) {
            const top = unit(corner);
            // Another corner straight behind it turns a side to the viewer.
            const behind = points.find(point => point !== corner)!;
            shows.set(text(corner), { top, up: unit(minus(behind, scale(top, dot(behind, top)))) });
        }
        return { points, faces, shows, step: shape.step };
    }

    const names = numbered(plain.map(face => face.normal), texts);
    const faces = plain.map((face, index): Face => {
        const centre = middle(face.points);
        // To a corner, on a kite the sharp one; on a square to an edge.
        const target = sides === 6 ? middle(face.points.slice(0, 2))
            : face.points.reduce((far, point) => Math.hypot(...minus(point, centre)) > Math.hypot(...minus(far, centre)) + SAME ? point : far);
        const up = unit(minus(target, centre));
        const inside = Math.min(...face.points.map((point, i) => Math.hypot(...minus(middle([point, face.points[(i + 1) % face.points.length]]), centre))));
        shows.set(names[index], { top: face.normal, up });
        return { ...face, labels: [{ text: names[index], at: centre, up, size: inside * (names[index].length > 1 ? 1.05 : 1.25) }] };
    });
    return { points, faces, shows, step: shape.step };
}

function buildCoin(text: string, other: string): Solid {
    const points = coin();
    const shows: Solid["shows"] = new Map([[text, { top: [0, 0, 1], up: [0, 1, 0] }]]);
    const faces = facesOf(points).map((face): Face => ({
        ...face,
        labels: Math.abs(face.normal[2]) < 0.5 ? [] : [{
            text: face.normal[2] > 0 ? text : other, at: middle(face.points), up: [0, 1, 0], size: text.length > 2 ? 0.7 : 0.95
        }]
    }));
    return { points, faces, shows, step: Math.PI };
}

const count = (from: number, to: number, by = 1) => Array.from({ length: (to - from) / by + 1 }, (_, i) => String(from + i * by));
const built = new Map<string, Solid>();

function once(key: string, make: () => Solid): Solid {
    const solid = built.get(key) ?? make();
    built.set(key, solid);
    return solid;
}

export interface SolidDie {
    solid: Solid;
    /** What it must land on. */
    text: string;
    sides: number;
}

/** The die, or for a d100 the two dice, that show a value. Dice nobody makes are a disc with the number on it. */
export function solidDice(sides: number, value: number): SolidDie[] {
    if (sides === 100) {
        const tens = Math.floor(value / 10) % 10;
        return [
            { solid: once("tens", () => build(10, ["00", ...count(10, 90, 10)])), text: tens === 0 ? "00" : String(tens * 10), sides: 10 },
            { solid: once("ones", () => build(10, count(0, 9))), text: String(value % 10), sides: 10 }
        ];
    }
    if (SHAPES[sides]) {
        return [{ solid: once(`d${sides}`, () => build(sides, count(1, sides))), text: String(value), sides }];
    }
    const other = String(sides === 2 ? 3 - value : value);
    return [{ solid: once(`coin-${value}-${other}`, () => buildCoin(String(value), other)), text: String(value), sides: 0 }];
}
