import { useEffect, useRef } from "react";

import { dieAt, FADE_MS, REST_MS, THROW_MS, type DiceThrow } from "./diceThrow";
import { drawDie } from "./drawDie";

/** Middle of each throw, as parts of the map. The results show below. */
const PLACES = [{ x: 0.5, y: 0.38 }, { x: 0.22, y: 0.3 }, { x: 0.78, y: 0.3 }];

interface Props {
    throws: DiceThrow[];
    /** To look at the dice themselves: large, in the middle, and they stay. */
    stay?: boolean;
    className?: string;
}

/** Dice that roll and stop on what the server rolled. */
export default function RollingDice({ throws, stay = false, className = "" }: Props) {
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
                const alpha = stay ? 1 : Math.min(1, Math.max(0, (THROW_MS + REST_MS - ms) / FADE_MS));
                if (alpha === 0) {
                    continue;
                }
                const place = stay ? { x: 0.5, y: 0.5 } : PLACES[thrown.place % PLACES.length];
                const radius = stay ? Math.min(width / (thrown.dice.length * 2.7 + 0.6), height * 0.3)
                    : Math.min(width, height) * 0.075 * Math.min(1, Math.sqrt(7 / thrown.dice.length));
                // As near to its place as it fits.
                const wide = (Math.max(...thrown.dice.map(die => Math.abs(die.end.x))) + 1.5) * radius;
                const high = (Math.max(...thrown.dice.map(die => Math.abs(die.end.y))) + 1.5) * radius;
                const middle = {
                    x: Math.max(wide, Math.min(width - wide, width * place.x)),
                    y: Math.max(high, Math.min(height - high, height * place.y))
                };
                // The nearer ones over the farther ones.
                for (const die of [...thrown.dice].sort((a, b) => dieAt(b, ms).y - dieAt(a, ms).y)) {
                    drawDie(context, die, thrown.skin, ms, middle, radius, alpha);
                }
            }
            // Dice that stay don't have to be drawn again once they lie still.
            if (!stay || throws.some(thrown => now - thrown.startedAt < THROW_MS + 400)) {
                frame = requestAnimationFrame(draw);
            }
        };
        frame = requestAnimationFrame(draw);
        return () => {
            cancelAnimationFrame(frame);
            context.setTransform(1, 0, 0, 1, 0, 0);
            context.clearRect(0, 0, element.width, element.height);
        };
    }, [throws, stay]);

    // The results are read out by the cards.
    return <canvas ref={canvas} aria-hidden className={`pointer-events-none size-full ${className}`} />;
}
