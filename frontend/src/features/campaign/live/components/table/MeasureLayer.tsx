import { useState } from "react";

import type { MapGrid } from "../../../maps/types/map";
import type { LiveMeasure, MeasureShape } from "../../types/live";
import { measurement, wholeSquares, type MapPoint } from "../../utils/grid";
import { pingColor } from "../../utils/tabletop";

interface Props {
    grid: MapGrid;
    width: number;
    height: number;
    scale: number;
    /** The tool in hand; null only shows what others measured. */
    tool: MeasureShape | null;
    /** Measurements shared by the others. */
    shared: LiveMeasure[];
    myUsername?: string;
    /** A finished drag. */
    onMeasure: (shape: MeasureShape, from: MapPoint, to: MapPoint) => void;
}

interface Drawn {
    shape: MeasureShape;
    from: MapPoint;
    to: MapPoint;
}

/** Screen pixels the pointer must travel before a press counts as a drag. */
const DRAG_START_PX = 4;

/**
 * Rulers and areas. With a tool in hand, dragging on the map measures instead of panning; the
 * wheel still zooms. A measurement starts exactly where the pointer went down and follows it,
 * whatever the grid; holding Shift rounds its length to whole squares.
 */
export default function MeasureLayer({ grid, width, height, scale, tool, shared, myUsername, onMeasure }: Props) {
    const [mine, setMine] = useState<Drawn | null>(null);
    const [dragging, setDragging] = useState(false);
    const map = { width, height };

    function pointAt(event: React.PointerEvent<SVGSVGElement>): MapPoint {
        const rect = event.currentTarget.getBoundingClientRect();
        return {
            x: Math.min(1, Math.max(0, (event.clientX - rect.left) / rect.width)),
            y: Math.min(1, Math.max(0, (event.clientY - rect.top) / rect.height))
        };
    }

    function endAt(event: React.PointerEvent<SVGSVGElement>, { shape, from, to }: Drawn): MapPoint {
        const point = pointAt(event);
        const started = to.x !== from.x || to.y !== from.y;
        if (!started && Math.hypot((point.x - from.x) * width, (point.y - from.y) * height) * scale < DRAG_START_PX) {
            return from;
        }
        return event.shiftKey ? wholeSquares(shape, from, point, grid, map) : point;
    }

    function draw(drawn: Drawn, username: string, name: string | null, key: string) {
        const result = measurement(drawn.shape, drawn.from, drawn.to, grid, map);
        if (!result) {
            return null;
        }
        const color = pingColor(username);
        return (
            <g key={key}>
                <path
                    d={result.path}
                    fill={drawn.shape === "RULER" ? "none" : color}
                    fillOpacity={0.25}
                    stroke="#000000"
                    strokeOpacity={0.6}
                    strokeWidth={5 / scale}
                    strokeLinecap="round"
                />
                <path d={result.path} fill="none" stroke={color} strokeWidth={3 / scale} strokeLinecap="round" />
                <circle cx={drawn.from.x * width} cy={drawn.from.y * height} r={5 / scale} fill={color} stroke="#000000" strokeWidth={1 / scale} />
                <text
                    x={drawn.to.x * width + 12 / scale}
                    y={drawn.to.y * height - 12 / scale}
                    fontSize={14 / scale}
                    fontWeight={700}
                    fill="#ffffff"
                    stroke="#000000"
                    strokeWidth={4 / scale}
                    paintOrder="stroke"
                >
                    {name ? `${name}: ${result.label}` : result.label}
                </text>
            </g>
        );
    }

    return (
        <svg
            className={`absolute inset-0 overflow-visible ${tool ? "cursor-crosshair touch-none" : "pointer-events-none"}`}
            style={{ zIndex: 25 }}
            width={width}
            height={height}
            role="img"
            aria-label="Measurements"
            onPointerDown={event => {
                if (!tool || event.button !== 0) {
                    return;
                }
                event.stopPropagation();
                event.currentTarget.setPointerCapture(event.pointerId);
                const from = pointAt(event);
                setMine({ shape: tool, from, to: from });
                setDragging(true);
            }}
            onPointerMove={event => {
                if (dragging && mine) {
                    event.stopPropagation();
                    setMine({ ...mine, to: endAt(event, mine) });
                }
            }}
            onPointerUp={event => {
                if (dragging && mine) {
                    event.stopPropagation();
                    setDragging(false);
                    if (measurement(mine.shape, mine.from, mine.to, grid, map)) {
                        onMeasure(mine.shape, mine.from, mine.to);
                    }
                }
            }}
            onPointerCancel={() => { setDragging(false); setMine(null); }}
            onDoubleClick={event => event.stopPropagation()}
        >
            {/* Catches the pointer everywhere on the map. */}
            {tool && <rect width={width} height={height} fill="transparent" />}
            {shared.map(item => draw(
                { shape: item.shape, from: { x: item.x, y: item.y }, to: { x: item.toX, y: item.toY } },
                item.username, item.name, `s${item.key}`))}
            {tool && mine && draw(mine, myUsername ?? "", null, "mine")}
        </svg>
    );
}
