import { useRef, useState } from "react";

import type { FogStroke, MapGrid } from "../../../maps/types/map";
import { fogRectangle, thinStroke } from "../../utils/fog";
import type { MapPoint } from "../../utils/grid";

interface Props {
    tool: FogStroke["shape"];
    reveal: boolean;
    /** The brush's radius, as a fraction of the map's width. */
    radius: number;
    grid: MapGrid | null;
    width: number;
    height: number;
    scale: number;
    /** A finished drag; resolves once the fog shows it, or it failed. */
    onPaint: (stroke: FogStroke) => Promise<void>;
}

/** Screen pixels between two points of a stroke. */
const STEP_PX = 3;

/**
 * GM: catches drags on the map and turns them into revealed or hidden areas. A stroke stays outlined
 * until the server has it. Wheel and pinch still zoom.
 */
export default function FogPaintLayer({ tool, reveal, radius, grid, width, height, scale, onPaint }: Props) {
    const [points, setPoints] = useState<MapPoint[]>([]);
    const [hover, setHover] = useState<MapPoint | null>(null);
    const [sent, setSent] = useState<{ key: number; stroke: FogStroke }[]>([]);
    const nextKey = useRef(0);
    const color = reveal ? "#fde68a" : "#6366f1";

    function pointAt(event: React.PointerEvent<SVGSVGElement>): MapPoint {
        const rect = event.currentTarget.getBoundingClientRect();
        return {
            x: Math.min(1, Math.max(0, (event.clientX - rect.left) / rect.width)),
            y: Math.min(1, Math.max(0, (event.clientY - rect.top) / rect.height))
        };
    }

    function strokeOf(drawn: MapPoint[]): FogStroke {
        return tool === "RECTANGLE"
            ? { shape: tool, reveal, points: fogRectangle(drawn[0], drawn[drawn.length - 1], grid, { width, height }) }
            : { shape: tool, reveal, points: thinStroke(drawn), radius };
    }

    async function finish() {
        const stroke = strokeOf(points);
        setPoints([]);
        const [a, b] = stroke.points;
        if (tool === "RECTANGLE" && (a.x === b.x || a.y === b.y)) {
            return; // a click, not an area
        }
        const key = ++nextKey.current;
        setSent(current => [...current, { key, stroke }]);
        await onPaint(stroke);
        setSent(current => current.filter(item => item.key !== key));
    }

    function draw(stroke: FogStroke, key: string) {
        const tint = stroke.reveal ? "#fde68a" : "#6366f1";
        if (stroke.shape === "RECTANGLE") {
            const [a, b] = stroke.points;
            return (
                <rect
                    key={key}
                    x={a.x * width}
                    y={a.y * height}
                    width={(b.x - a.x) * width}
                    height={(b.y - a.y) * height}
                    fill={tint}
                    fillOpacity={0.3}
                    stroke={tint}
                    strokeWidth={2 / scale}
                />
            );
        }
        // Twice the first point, so a single click draws a dot.
        const line = [stroke.points[0], ...stroke.points].map(point => `${point.x * width} ${point.y * height}`).join("L");
        return (
            <path
                key={key}
                d={`M${line}`}
                fill="none"
                stroke={tint}
                strokeOpacity={0.4}
                strokeWidth={2 * (stroke.radius ?? 0) * width}
                strokeLinecap="round"
                strokeLinejoin="round"
            />
        );
    }

    return (
        <svg
            className="absolute inset-0 cursor-crosshair touch-none"
            style={{ zIndex: 25 }}
            width={width}
            height={height}
            role="img"
            aria-label={`Drag to ${reveal ? "reveal" : "hide"} an area`}
            onPointerDown={event => {
                if (event.button !== 0 || !event.isPrimary) {
                    return;
                }
                event.stopPropagation();
                event.currentTarget.setPointerCapture(event.pointerId);
                setPoints([pointAt(event)]);
            }}
            onPointerMove={event => {
                const point = pointAt(event);
                setHover(point);
                if (points.length === 0 || !event.isPrimary) {
                    return;
                }
                event.stopPropagation();
                const last = points[points.length - 1];
                if (Math.hypot((point.x - last.x) * width, (point.y - last.y) * height) * scale >= STEP_PX) {
                    setPoints([...points, point]);
                }
            }}
            onPointerUp={event => {
                if (points.length > 0 && event.isPrimary) {
                    event.stopPropagation();
                    void finish();
                }
            }}
            onPointerCancel={() => setPoints([])}
            onPointerLeave={() => setHover(null)}
            onDoubleClick={event => event.stopPropagation()}
        >
            <rect width={width} height={height} fill="transparent" />
            {sent.map(item => draw(item.stroke, `s${item.key}`))}
            {points.length > 0 && draw(strokeOf(points), "mine")}
            {tool === "BRUSH" && hover && (
                <circle cx={hover.x * width} cy={hover.y * height} r={radius * width} fill="none" stroke={color} strokeWidth={2 / scale} />
            )}
        </svg>
    );
}
