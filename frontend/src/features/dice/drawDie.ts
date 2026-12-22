import { dieAt, THROW_MS, type ThrownDie } from "./diceThrow";
import type { DiceSkin } from "./skin";
import { add, apply, cross, dot, isMarked, multiply, scale, turn, unit, type Face, type Vec } from "./solids";
import { blend, brightness, colourOf, textureOf, type Colour } from "./texture";

/** Seen from above, and a little from the front: a die shows its sides too. */
const TILT = 0.42;
const VIEW = turn([1, 0, 0], -TILT);
/** How far away the eye is, in radii. */
const EYE = 9;
const LIGHT = unit([-0.45, 0.55, 1]);

const HIGHLIGHTS: Record<"crit" | "fumble", Colour> = { crit: [5, 150, 105], fumble: [200, 30, 40] };
const WHITE: Colour = [255, 255, 255];
const BLACK: Colour = [0, 0, 0];

const css = (colour: Colour, alpha = 1) => `rgb(${colour.map(value => Math.round(Math.max(0, Math.min(255, value)))).join(" ")} / ${alpha})`;
const lighter = (colour: Colour, light: number) => colour.map(value => value * light) as unknown as Colour;

/** Draws a die {@code ms} after its throw; {@code middle} of the throw and {@code radius} in pixels of the canvas. */
export function drawDie(
    context: CanvasRenderingContext2D, die: ThrownDie, skin: DiceSkin, ms: number, middle: { x: number; y: number }, radius: number, alpha: number
) {
    const { x, y, z, turned } = dieAt(die, ms);
    const orientation = multiply(VIEW, turned);
    // After it lies still: a dropped die fades, a natural 20 or 1 lights up.
    const still = Math.min(1, Math.max(0, (ms - THROW_MS) / 300));
    const highlight = die.highlight && still > 0 ? HIGHLIGHTS[die.highlight] : null;
    const ground = { x: middle.x + x * radius, y: middle.y - y * Math.cos(TILT) * radius };
    const visible = alpha * (die.kept ? 1 : 1 - still * 0.65);
    const own = colourOf(skin.color);
    const texture = textureOf(skin.style, skin.color);
    const gem = skin.style === "GEM", metal = skin.style === "METAL", ember = skin.style === "EMBER";

    // Farther from the light, and softer, the higher it is.
    context.setTransform(1, 0, 0, 1, 0, 0);
    context.globalAlpha = visible * Math.max(0.12, (gem ? 0.45 : 0.6) - z * 0.12);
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
    const outline = (face: Face) => {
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
    };
    /** Makes a unit of the canvas {@code unitSize} radii on a side of the die, from {@code at}, as the eye sees it. */
    const layOn = (at: Vec, right: Vec, up: Vec, unitSize: number) => {
        const origin = project(at);
        const toRight = project(add(at, scale(right, 0.1)));
        const toTop = project(add(at, scale(up, 0.1)));
        const per = unitSize * 10;
        context.setTransform(
            (toRight.x - origin.x) * per, (toRight.y - origin.y) * per,
            (origin.x - toTop.x) * per, (origin.y - toTop.y) * per,
            origin.x, origin.y);
    };

    if (highlight) {
        const glow = context.createRadialGradient(centre.x, centre.y, size * 0.8, centre.x, centre.y, size * 2.3);
        glow.addColorStop(0, css(highlight, 0.85 * still));
        glow.addColorStop(1, css(highlight, 0));
        context.fillStyle = glow;
        context.fillRect(centre.x - size * 2.3, centre.y - size * 2.3, size * 4.6, size * 4.6);
    }

    context.lineJoin = "round";
    const seen = die.solid.faces.map((face, index) => {
        const normal = apply(orientation, face.normal);
        const lit = Math.max(0, dot(normal, LIGHT));
        const front = dot(normal, add([0, 0, EYE], scale(apply(orientation, face.points[0]), -1))) > 0;
        return { face, index, normal, lit, front };
    });

    if (gem) {
        // The far sides shine through.
        for (const { face, normal } of seen.filter(side => !side.front)) {
            outline(face);
            context.fillStyle = css(blend(own, BLACK, 0.45 - 0.35 * Math.abs(dot(normal, LIGHT))), 0.75);
            context.fill();
            context.lineWidth = Math.max(1, size * 0.03);
            context.strokeStyle = css(blend(own, WHITE, 0.45), 0.7);
            context.stroke();
        }
    }

    // It is convex: the sides that face the eye never cover each other.
    for (const { face, index, normal, lit } of seen.filter(side => side.front)) {
        const label = face.labels[0];
        const shine = metal ? lit ** 9 * 0.65 : gem ? lit ** 14 * 0.6 : lit ** 12 * 0.18;
        const light = ember ? 0.7 + 0.3 * lit : metal ? 0.3 + 0.75 * lit : 0.4 + 0.65 * lit;
        outline(face);
        if (texture && label) {
            context.save();
            context.clip();
            const up = apply(orientation, label.up);
            layOn(apply(orientation, label.at), cross(up, normal), up, 1);
            // Each side from another part of the picture. The picture is wider than any side, from wherever it starts.
            const shift = index * 0.37 % 1;
            context.drawImage(texture, -1.6 - shift, -1.6 - (index * 0.61 % 1), 4.2, 4.2);
            context.restore();
            outline(face);
            context.fillStyle = css(BLACK, Math.max(0, 1 - light));
            context.fill();
        } else {
            context.fillStyle = css(lighter(own, light), gem ? 0.5 : 1);
            context.fill();
        }
        if (shine > 0.02) {
            context.fillStyle = css(WHITE, shine);
            context.fill();
        }
        if (highlight) {
            context.fillStyle = css(lighter(highlight, 0.5 + 0.8 * lit), 0.7 * still);
            context.fill();
        }
        context.lineWidth = Math.max(1, size * 0.035);
        const edge = highlight ? blend(own, highlight, still) : own;
        // The thin sides of a coin have no edges of their own.
        context.strokeStyle = label ? css(blend(lighter(edge, 0.8 + 0.5 * lit), WHITE, gem || metal ? 0.4 : 0.15)) : css(lighter(edge, light));
        context.stroke();
    }

    const numbers = highlight ? blend(colourOf(skin.numbers), WHITE, still) : colourOf(skin.numbers);
    // A thin edge keeps them readable on any pattern.
    const rim = css(brightness(numbers) > 0.5 ? BLACK : WHITE, 0.45);
    context.textAlign = "center";
    context.textBaseline = "alphabetic";
    context.font = "700 100px system-ui, sans-serif";
    for (const { face, normal } of seen) {
        for (const label of face.labels) {
            const at = apply(orientation, label.at);
            const facing = dot(normal, unit(add([0, 0, EYE], scale(at, -1))));
            if (facing <= 0.08) {
                continue;
            }
            // The text lies on the side: its two directions, as the eye sees them.
            const up = apply(orientation, label.up);
            layOn(at, cross(up, normal), up, label.size / 100);
            context.globalAlpha = visible * Math.min(1, facing * 1.6);
            if (skin.style !== "SOLID") {
                context.strokeStyle = rim;
                context.lineWidth = 12;
                context.strokeText(label.text, 0, 36);
            }
            context.fillStyle = css(numbers);
            context.fillText(label.text, 0, 36);
            if (isMarked(label.text, die.sides)) {
                context.fillRect(-22, 45, 44, 8);
            }
        }
    }
}
