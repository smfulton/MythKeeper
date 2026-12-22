import { useEffect, useRef } from "react";

import { dieAt, FADE_MS, REST_MS, THROW_MS, type DiceThrow, type ThrownDie } from "../utils/diceThrow";
import { add, apply, cross, dot, isMarked, multiply, scale, turn, unit, type Vec } from "../utils/solids";

/** Middle of each throw, as parts of the map. The results show below. */
const PLACES = [{ x: 0.5, y: 0.38 }, { x: 0.22, y: 0.3 }, { x: 0.78, y: 0.3 }];

/** Seen from above, and a little from the front: a die shows its sides too. */
const TILT = 0.42;
const VIEW = turn([1, 0, 0], -TILT);
/** How far away the eye is, in radii. */
const EYE = 9;
const LIGHT = unit([-0.45, 0.55, 1]);

type Colour = readonly [number, number, number];
const COLOURS: Record<"normal" | "crit" | "fumble", Colour> = { normal: [84, 70, 229], crit: [5, 150, 105], fumble: [200, 30, 40] };

const blend = (from: Colour, to: Colour, part: number) => from.map((value, i) => value + (to[i] - value) * part) as unknown as Colour;
const css = (colour: Colour, light: number) => `rgb(${colour.map(value => Math.round(Math.min(255, value * light))).join(" ")})`;

function drawDie(context: CanvasRenderingContext2D, die: ThrownDie, ms: number, middle: { x: number; y: number }, radius: number, alpha: number) {
    const { x, y, z, turned } = dieAt(die, ms);
    const orientation = multiply(VIEW, turned);
    // After it lies still: a dropped die fades, a natural 20 or 1 lights up.
    const still = Math.min(1, Math.max(0, (ms - THROW_MS) / 300));
    const colour = die.highlight ? blend(COLOURS.normal, COLOURS[die.highlight], still) : COLOURS.normal;
    const ground = { x: middle.x + x * radius, y: middle.y - y * Math.cos(TILT) * radius };
    const visible = alpha * (die.kept ? 1 : 1 - still * 0.65);

    // Farther from the light, and softer, the higher it is.
    context.setTransform(1, 0, 0, 1, 0, 0);
    context.globalAlpha = visible * Math.max(0.12, 0.6 - z * 0.12);
    const shadow = { x: ground.x + z * radius * 0.35, y: ground.y + z * radius * 0.3, r: radius * (1.05 + z * 0.15) };
    const soft = context.createRadialGradient(shadow.x, shadow.y, shadow.r * 0.4, shadow.x, shadow.y, shadow.r * 1.25);
    soft.addColorStop(0, "#000");
    soft.addColorStop(1, "#0000");
    context.fillStyle = soft;
    context.fillRect(shadow.x - shadow.r * 1.3, shadow.y - shadow.r * 1.3, shadow.r * 2.6, shadow.r * 2.6);

    context.globalAlpha = visible;
    const centre = { x: ground.x, y: ground.y - z * Math.sin(TILT) * radius };
    const size = radius * (1 + z * 0.05);
    const project = (point: Vec) => {
        const near = size * EYE / (EYE - point[2]);
        return { x: centre.x + point[0] * near, y: centre.y - point[1] * near };
    };

    if (die.highlight && still > 0) {
        const glow = context.createRadialGradient(centre.x, centre.y, size * 0.8, centre.x, centre.y, size * 2.3);
        glow.addColorStop(0, `rgb(${COLOURS[die.highlight].join(" ")} / ${0.85 * still})`);
        glow.addColorStop(1, `rgb(${COLOURS[die.highlight].join(" ")} / 0)`);
        context.fillStyle = glow;
        context.fillRect(centre.x - size * 2.3, centre.y - size * 2.3, size * 4.6, size * 4.6);
    }

    // It is convex: the sides that face the eye never cover each other.
    for (const face of die.solid.faces) {
        const normal = apply(orientation, face.normal);
        if (dot(normal, add([0, 0, EYE], scale(apply(orientation, face.points[0]), -1))) <= 0) {
            continue;
        }
        const lit = Math.max(0, dot(normal, LIGHT));
        context.beginPath();
        face.points.forEach((point, index) => {
            const at = project(apply(orientation, point));
            if (index === 0) {
                context.moveTo(at.x, at.y);
            } else {
                context.lineTo(at.x, at.y);
            }
        });
        context.closePath();
        context.fillStyle = css(colour, 0.35 + 0.75 * lit + 0.35 * lit ** 12);
        context.fill();
        context.lineJoin = "round";
        context.lineWidth = Math.max(1, size * 0.035);
        // The thin sides of a coin have no edges of their own.
        context.strokeStyle = face.labels.length > 0 ? css(colour, 0.75 + 0.9 * lit) : css(colour, 0.35 + 0.75 * lit);
        context.stroke();
    }

    context.fillStyle = "#fff";
    context.textAlign = "center";
    context.textBaseline = "alphabetic";
    context.font = "700 100px system-ui, sans-serif";
    for (const face of die.solid.faces) {
        const normal = apply(orientation, face.normal);
        for (const label of face.labels) {
            const at = apply(orientation, label.at);
            const facing = dot(normal, unit(add([0, 0, EYE], scale(at, -1))));
            if (facing <= 0.08) {
                continue;
            }
            // The text lies on the side: its two directions, as the eye sees them.
            const up = apply(orientation, label.up);
            const right = cross(up, normal);
            const origin = project(at);
            const toRight = project(add(at, scale(right, 0.1)));
            const toTop = project(add(at, scale(up, 0.1)));
            const per = label.size / 100 * 10;
            context.setTransform(
                (toRight.x - origin.x) * per, (toRight.y - origin.y) * per,
                (origin.x - toTop.x) * per, (origin.y - toTop.y) * per,
                origin.x, origin.y);
            context.globalAlpha = visible * Math.min(1, facing * 1.6);
            context.fillText(label.text, 0, 36);
            if (isMarked(label.text, die.sides)) {
                context.fillRect(-22, 45, 44, 8);
            }
        }
    }
}

/** Dice that roll over the map and stop on what the server rolled. */
export default function RollingDice({ throws }: { throws: DiceThrow[] }) {
    const canvas = useRef<HTMLCanvasElement>(null);

    useEffect(() => {
        const element = canvas.current;
        const context = element?.getContext("2d");
        if (!element || !context || throws.length === 0) {
            return;
        }
        let frame = 0;
        const draw = () => {
            // A sharp picture costs a TV too much; between the two is enough.
            const density = Math.min(window.devicePixelRatio || 1, 1.5);
            const width = Math.round(element.clientWidth * density);
            const height = Math.round(element.clientHeight * density);
            if (element.width !== width || element.height !== height) {
                element.width = width;
                element.height = height;
            }
            context.setTransform(1, 0, 0, 1, 0, 0);
            context.globalAlpha = 1;
            context.clearRect(0, 0, width, height);
            const now = performance.now();
            for (const thrown of throws) {
                const ms = now - thrown.startedAt;
                const alpha = Math.min(1, Math.max(0, (THROW_MS + REST_MS - ms) / FADE_MS));
                if (alpha === 0) {
                    continue;
                }
                const place = PLACES[thrown.place % PLACES.length];
                const radius = Math.min(width, height) * 0.075 * Math.min(1, Math.sqrt(7 / thrown.dice.length));
                // As near to its place as it fits.
                const wide = (Math.max(...thrown.dice.map(die => Math.abs(die.end.x))) + 1.5) * radius;
                const high = (Math.max(...thrown.dice.map(die => Math.abs(die.end.y))) + 1.5) * radius;
                const middle = {
                    x: Math.max(wide, Math.min(width - wide, width * place.x)),
                    y: Math.max(high, Math.min(height - high, height * place.y))
                };
                // The nearer ones over the farther ones.
                for (const die of [...thrown.dice].sort((a, b) => dieAt(b, ms).y - dieAt(a, ms).y)) {
                    drawDie(context, die, ms, middle, radius, alpha);
                }
            }
            frame = requestAnimationFrame(draw);
        };
        frame = requestAnimationFrame(draw);
        return () => {
            cancelAnimationFrame(frame);
            context.setTransform(1, 0, 0, 1, 0, 0);
            context.clearRect(0, 0, element.width, element.height);
        };
    }, [throws]);

    // The results are read out by the cards.
    return <canvas ref={canvas} aria-hidden className="pointer-events-none absolute inset-0 z-40 size-full" />;
}
