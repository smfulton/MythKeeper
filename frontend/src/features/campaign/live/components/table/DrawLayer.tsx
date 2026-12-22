import { useId, useRef, useState } from "react";

import type { DrawSettings, EraserStroke, MapDrawing, NewDrawing } from "../../../maps/drawings/drawing";
import { linePath, shapeOf, simplify, sizeOf, snapPoint, straighten } from "../../../maps/drawings/drawings";
import type { MapGrid } from "../../../maps/types/map";
import { thinStroke } from "../../utils/fog";
import type { MapPoint, MapSize } from "../../utils/grid";
import { Drawing, Drawings } from "./DrawingLayer";

interface Props extends MapSize {
    drawings: MapDrawing[];
    /** Null when nobody draws here now: only shows. */
    settings: DrawSettings | null;
    grid: MapGrid | null;
    scale: number;
    /** Whose drawings the eraser takes; missing for everyone's. */
    eraseOnly?: string;
    /** Both resolve once the map shows it, or it failed. */
    onDraw: (drawing: NewDrawing) => Promise<void>;
    onErase: (stroke: EraserStroke) => Promise<void>;
}

/** Screen pixels between two points of a stroke. */
const STEP_PX = 2;
/** Screen pixels a stroke may differ from what the hand did, to save points. */
const TOLERANCE_PX = 0.6;
/** The server takes at most 1000 points for a drawing and 200 for the eraser. */
const MAX_LINE = 900;
const MAX_ERASER = 200;

const flat = (points: MapPoint[]) => points.flatMap(point => [point.x, point.y]);

/**
 * The drawings, and the drags that add to them or erase them. What the hand does shows at once, and stays until
 * the server has it. Wheel, right-drag and a second finger still move the map.
 */
export default function DrawLayer({ drawings, settings, grid, width, height, scale, eraseOnly, onDraw, onErase }: Props) {
    const [points, setPoints] = useState<MapPoint[]>([]);
    const [straight, setStraight] = useState(false);
    const [hover, setHover] = useState<MapPoint | null>(null);
    const [writing, setWriting] = useState<MapPoint | null>(null);
    const [sent, setSent] = useState<{ key: number; drawing?: NewDrawing; rubbed?: EraserStroke }[]>([]);
    const nextKey = useRef(0);
    const maskId = useId();
    const map = { width, height };
    const tool = settings?.tool ?? null;
    const size = settings && tool ? sizeOf(tool, settings.size) : 0;

    function pointAt(event: { clientX: number; clientY: number }, rect: DOMRect): MapPoint {
        return {
            x: Math.min(1, Math.max(0, (event.clientX - rect.left) / rect.width)),
            y: Math.min(1, Math.max(0, (event.clientY - rect.top) / rect.height))
        };
    }

    function eraserOf(way: MapPoint[]): EraserStroke {
        return { points: flat(thinStroke(simplify(way, map, Math.max(TOLERANCE_PX / scale, size * width * 0.1)), MAX_ERASER)), radius: size, onlyMine: !!settings?.onlyMine };
    }

    /** What the drag so far draws; null while it is too short to be a shape. */
    function drawn(way: MapPoint[], shift: boolean): NewDrawing | null {
        if (!settings || !tool || way.length === 0) {
            return null;
        }
        const look = { color: settings.color, size, marker: tool === "MARKER", gmOnly: settings.gmOnly };
        if (tool === "PEN" || tool === "MARKER") {
            const line = shift && way.length > 1 ? [way[0], straighten("LINE", way[0], way[way.length - 1], map)] : simplify(way, map, TOLERANCE_PX / scale);
            return { ...look, lines: [flat(thinStroke(line, MAX_LINE)).map(value => Math.min(1, Math.max(0, value)))], fill: [] };
        }
        let from = way[0];
        let to = way[way.length - 1];
        if (settings.snap && grid) {
            from = snapPoint(from, grid, map);
            to = snapPoint(to, grid, map);
        }
        if (shift) {
            to = straighten(tool, from, to, map);
        }
        if (Math.hypot((to.x - from.x) * width, (to.y - from.y) * height) * scale < 4) {
            return null;
        }
        return { ...look, ...shapeOf(tool, from, to, map, size, settings.filled) };
    }

    async function send(item: { drawing?: NewDrawing; rubbed?: EraserStroke }) {
        const key = ++nextKey.current;
        setSent(current => [...current, { key, ...item }]);
        await (item.drawing ? onDraw(item.drawing) : item.rubbed && onErase(item.rubbed));
        setSent(current => current.filter(other => other.key !== key));
    }

    function finish(shift: boolean) {
        setPoints([]);
        if (tool === "TEXT") {
            setWriting(points[points.length - 1]);
        } else if (tool === "ERASER") {
            void send({ rubbed: eraserOf(points) });
        } else {
            const drawing = drawn(points, shift);
            if (drawing) {
                void send({ drawing });
            }
        }
    }

    function write(text: string) {
        const at = writing;
        setWriting(null);
        if (at && settings && text.trim()) {
            void send({ drawing: { color: settings.color, size: sizeOf("TEXT", settings.size), marker: false, gmOnly: settings.gmOnly, text: text.trim(), x: at.x, y: at.y } });
        }
    }

    const rubbing = tool === "ERASER" && points.length > 0 ? eraserOf(points) : null;
    const rubbed = [...sent.flatMap(item => item.rubbed ?? []), ...(rubbing ? [rubbing] : [])];
    const mine = tool && tool !== "ERASER" && tool !== "TEXT" ? drawn(points, straight) : null;

    return (
        <>
            <svg className="pointer-events-none absolute inset-0" width={width} height={height} role="img" aria-label="Drawings">
                {rubbed.length > 0 && (
                    <mask id={maskId} maskUnits="userSpaceOnUse" x={0} y={0} width={width} height={height}>
                        <rect width={width} height={height} fill="white" />
                        {rubbed.map((stroke, i) => (
                            <path
                                key={i}
                                d={linePath([stroke.points], map)}
                                fill="none"
                                stroke="black"
                                strokeWidth={2 * stroke.radius * width}
                                strokeLinecap="round"
                                strokeLinejoin="round"
                            />
                        ))}
                    </mask>
                )}
                <Drawings drawings={drawings} width={width} height={height} mask={rubbed.length > 0 ? `url(#${maskId})` : undefined} maskOnly={eraseOnly} />
                {sent.map(item => item.drawing && <Drawing key={item.key} drawing={item.drawing} width={width} height={height} />)}
                {mine && <Drawing drawing={mine} width={width} height={height} />}
            </svg>

            {settings && tool && (
                <svg
                    data-yields-touch
                    className={`absolute inset-0 touch-none ${tool === "ERASER" ? "cursor-none" : tool === "TEXT" ? "cursor-text" : "cursor-crosshair"}`}
                    // Above the tokens, so that a stroke may start on one.
                    style={{ zIndex: 25 }}
                    width={width}
                    height={height}
                    role="img"
                    aria-label={tool === "ERASER" ? "Drag to erase" : tool === "TEXT" ? "Press where to write" : "Drag to draw"}
                    onPointerDown={event => {
                        if (!event.isPrimary) {
                            setPoints([]); // a second finger moves and zooms the map
                            return;
                        }
                        // While writing, this press only finishes the text.
                        if (event.button !== 0) {
                            return;
                        }
                        event.stopPropagation();
                        if (writing) {
                            return;
                        }
                        event.currentTarget.setPointerCapture(event.pointerId);
                        setStraight(event.shiftKey);
                        setPoints([pointAt(event, event.currentTarget.getBoundingClientRect())]);
                    }}
                    onPointerMove={event => {
                        const rect = event.currentTarget.getBoundingClientRect();
                        setHover(pointAt(event, rect));
                        if (points.length === 0 || !event.isPrimary) {
                            return;
                        }
                        event.stopPropagation();
                        setStraight(event.shiftKey);
                        // Quick strokes have more places than the browser tells at first.
                        const moves = event.nativeEvent.getCoalescedEvents?.() ?? [];
                        const next = [...points];
                        for (const move of moves.length > 0 ? moves : [event.nativeEvent]) {
                            const point = pointAt(move, rect);
                            const last = next[next.length - 1];
                            if (Math.hypot((point.x - last.x) * width, (point.y - last.y) * height) * scale >= STEP_PX) {
                                next.push(point);
                            }
                        }
                        setPoints(next);
                    }}
                    onPointerUp={event => {
                        if (points.length > 0 && event.isPrimary) {
                            event.stopPropagation();
                            finish(event.shiftKey);
                        }
                    }}
                    onPointerCancel={() => setPoints([])}
                    onPointerLeave={() => setHover(null)}
                    onDoubleClick={event => event.stopPropagation()}
                >
                    <rect width={width} height={height} fill="transparent" />
                    {tool === "ERASER" && hover && (
                        <g fill="none" strokeWidth={1.5 / scale}>
                            <circle cx={hover.x * width} cy={hover.y * height} r={size * width + 1.5 / scale} stroke="#000000" />
                            <circle cx={hover.x * width} cy={hover.y * height} r={size * width} stroke="#ffffff" />
                        </g>
                    )}
                </svg>
            )}

            {settings && writing && (
                <input
                    autoFocus
                    aria-label="Text on the map"
                    placeholder="Write, then Enter"
                    maxLength={100}
                    onPointerDown={event => event.stopPropagation()}
                    onBlur={event => write(event.currentTarget.value)}
                    onKeyDown={event => {
                        if (event.key === "Enter") {
                            event.currentTarget.blur();
                        } else if (event.key === "Escape") {
                            event.currentTarget.value = "";
                            event.currentTarget.blur();
                        }
                    }}
                    className="absolute rounded border-dashed border-white bg-black/50 font-bold leading-tight outline-none placeholder:text-white/60"
                    style={{
                        zIndex: 26,
                        left: writing.x * width,
                        top: writing.y * height,
                        transform: "translateY(-50%)",
                        fontSize: sizeOf("TEXT", settings.size) * width,
                        width: "12em",
                        borderWidth: 1 / scale,
                        color: settings.color
                    }}
                />
            )}
        </>
    );
}
