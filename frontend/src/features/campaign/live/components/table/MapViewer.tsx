import { useCallback, useEffect, useImperativeHandle, useRef, useState, type ReactNode, type Ref } from "react";
import { ImageOff, Loader2 } from "lucide-react";

import type { MapImageState } from "../../../maps/hooks/useMapImage";

export interface MapViewerHandle {
    fit: () => void;
    zoomBy: (factor: number) => void;
    /** Pans so the point (fractions of the map) is in the middle of the screen. */
    centerOn: (fx: number, fy: number) => void;
    /** The middle of the screen, as fractions of the map (kept on the map). */
    screenCenter: () => { fx: number; fy: number };
    /** The point in the middle of the screen and the zoom as a multiple of "fit". */
    getView: () => { fx: number; fy: number; zoom: number };
    /** Glides to a point and zoom (as from getView, perhaps on another screen). */
    goTo: (fx: number, fy: number, zoom: number) => void;
}

export type { MapBox } from "../../utils/tabletop";
import type { MapBox } from "../../utils/tabletop";

interface Props {
    image: MapImageState;
    /** The picture's size in pixels (from the server, so fitting works before it loads). */
    width: number;
    height: number;
    name: string;
    /** Drawn on top of the picture, in map pixels (tokens). Gets the current zoom. */
    overlay?: (scale: number) => ReactNode;
    /** A click on the map that wasn't a drag. */
    onBackgroundClick?: () => void;
    /** Shift + drag on the map draws a selection box. */
    onBoxSelect?: (box: MapBox, additive: boolean) => void;
    /** Something dragged from the party panel was dropped at (fx, fy). */
    onDropData?: (data: string, fx: number, fy: number) => void;
    /** Holding still on the map (a ping). */
    onLongPress?: (fx: number, fy: number) => void;
    /** The drag-and-drop type to accept for onDropData. */
    dropType?: string;
    /** Without the zoom in the corner. */
    bare?: boolean;
    ref?: Ref<MapViewerHandle>;
}

interface View {
    x: number;
    y: number;
    scale: number;
}

const MAX_SCALE = 8;
/** How far past "fit" you may zoom out. */
const MIN_FIT_FRACTION = 0.25;
/** Movement (px) under which a press counts as a click, not a drag. */
const CLICK_SLOP = 4;
/** How long to hold still for a ping. */
const LONG_PRESS_MS = 500;
/** How long a "look here" glide takes. */
const GLIDE_MS = 450;

/**
 * Pan and zoom a map picture: drag to pan (with the right or middle button also while a tool, which
 * takes the left one, is on, and over tokens), wheel or pinch to zoom (around the pointer),
 * and fit to the screen. Built on pointer events and a CSS transform, so it works with a
 * mouse, a pen and touch, and scales to big images without redrawing.
 */
export default function MapViewer({ image, width, height, name, overlay, onBackgroundClick, onBoxSelect, onDropData, onLongPress, dropType, bare, ref }: Props) {
    const frame = useRef<HTMLDivElement>(null);
    const [view, setView] = useState<View>({ x: 0, y: 0, scale: 1 });
    const viewRef = useRef(view);
    useEffect(() => {
        viewRef.current = view;
    }, [view]);
    const pointers = useRef(new Map<number, { x: number; y: number }>());
    /** Fingers that a tool has, but gives up once a second one comes to pinch (data-yields-touch). */
    const lent = useRef(new Map<number, { x: number; y: number }>());
    const press = useRef<{ x: number; y: number; moved: boolean; box: boolean; additive: boolean } | null>(null);
    const [box, setBox] = useState<{ x1: number; y1: number; x2: number; y2: number } | null>(null);
    const fitted = useRef(false);
    const holdTimer = useRef<number | undefined>(undefined);
    const [gliding, setGliding] = useState(false);
    const glideTimer = useRef<number | undefined>(undefined);
    /** Dragging with the right or middle button. */
    const [panning, setPanning] = useState(false);

    useEffect(() => () => {
        window.clearTimeout(holdTimer.current);
        window.clearTimeout(glideTimer.current);
    }, []);

    // The browser's menu opens where the right button is let go, perhaps beside the map.
    useEffect(() => {
        if (!panning) {
            return;
        }
        const noMenu = (event: Event) => event.preventDefault();
        window.addEventListener("contextmenu", noMenu);
        // The menu comes just after the button is up.
        return () => void window.setTimeout(() => window.removeEventListener("contextmenu", noMenu), 100);
    }, [panning]);

    function cancelHold() {
        window.clearTimeout(holdTimer.current);
        holdTimer.current = undefined;
    }

    const fitScale = useCallback(() => {
        const rect = frame.current?.getBoundingClientRect();
        if (!rect || rect.width === 0 || rect.height === 0) {
            return 1;
        }
        return Math.min(rect.width / width, rect.height / height) * 0.95;
    }, [width, height]);

    const fit = useCallback(() => {
        const rect = frame.current?.getBoundingClientRect();
        if (!rect) {
            return;
        }
        const scale = fitScale();
        setView({ scale, x: (rect.width - width * scale) / 2, y: (rect.height - height * scale) / 2 });
    }, [fitScale, width, height]);

    /** Zooms by a factor, keeping the screen point (px, py) still. */
    const zoomAt = useCallback((factor: number, px?: number, py?: number) => {
        const rect = frame.current?.getBoundingClientRect();
        if (!rect) {
            return;
        }
        const minScale = fitScale() * MIN_FIT_FRACTION;
        const cx = px ?? rect.width / 2;
        const cy = py ?? rect.height / 2;
        setView(current => {
            const scale = Math.min(MAX_SCALE, Math.max(minScale, current.scale * factor));
            const applied = scale / current.scale;
            return { scale, x: cx - (cx - current.x) * applied, y: cy - (cy - current.y) * applied };
        });
    }, [fitScale]);

    const centerOn = useCallback((fx: number, fy: number) => {
        const rect = frame.current?.getBoundingClientRect();
        if (!rect) {
            return;
        }
        setView(current => ({
            ...current,
            x: rect.width / 2 - fx * width * current.scale,
            y: rect.height / 2 - fy * height * current.scale
        }));
    }, [width, height]);

    /** A screen point as fractions of the map. */
    const toMap = useCallback((clientX: number, clientY: number) => {
        const rect = frame.current?.getBoundingClientRect();
        const current = viewRef.current;
        if (!rect) {
            return { fx: 0.5, fy: 0.5 };
        }
        return {
            fx: (clientX - rect.left - current.x) / (width * current.scale),
            fy: (clientY - rect.top - current.y) / (height * current.scale)
        };
    }, [width, height]);

    const screenCenter = useCallback(() => {
        const rect = frame.current?.getBoundingClientRect();
        if (!rect) {
            return { fx: 0.5, fy: 0.5 };
        }
        const { fx, fy } = toMap(rect.left + rect.width / 2, rect.top + rect.height / 2);
        return { fx: Math.min(0.95, Math.max(0.05, fx)), fy: Math.min(0.95, Math.max(0.05, fy)) };
    }, [toMap]);

    const getView = useCallback(() => {
        const rect = frame.current?.getBoundingClientRect();
        const { fx, fy } = rect ? toMap(rect.left + rect.width / 2, rect.top + rect.height / 2) : { fx: 0.5, fy: 0.5 };
        return {
            fx: Math.min(1, Math.max(0, fx)),
            fy: Math.min(1, Math.max(0, fy)),
            zoom: viewRef.current.scale / fitScale()
        };
    }, [toMap, fitScale]);

    const goTo = useCallback((fx: number, fy: number, zoom: number) => {
        const rect = frame.current?.getBoundingClientRect();
        if (!rect) {
            return;
        }
        const fitAt = fitScale();
        const scale = Math.min(MAX_SCALE, Math.max(fitAt * MIN_FIT_FRACTION, fitAt * zoom));
        fitted.current = true;
        setGliding(true);
        window.clearTimeout(glideTimer.current);
        glideTimer.current = window.setTimeout(() => setGliding(false), GLIDE_MS);
        setView({ scale, x: rect.width / 2 - fx * width * scale, y: rect.height / 2 - fy * height * scale });
    }, [fitScale, width, height]);

    useImperativeHandle(ref, () => ({ fit, zoomBy: factor => zoomAt(factor), centerOn, screenCenter, getView, goTo }),
        [fit, zoomAt, centerOn, screenCenter, getView, goTo]);

    // Fit when a map opens; keep the view when the window is resized (refit only if never fitted).
    useEffect(() => {
        fitted.current = false;
        const element = frame.current;
        if (!element) {
            return;
        }
        const observer = new ResizeObserver(() => {
            if (!fitted.current && element.clientWidth > 0) {
                fitted.current = true;
                fit();
            }
        });
        observer.observe(element);
        return () => observer.disconnect();
    }, [fit]);

    // The wheel listener must be non-passive to stop the page from scrolling.
    useEffect(() => {
        const element = frame.current;
        if (!element) {
            return;
        }
        const onWheel = (event: WheelEvent) => {
            event.preventDefault();
            const rect = element.getBoundingClientRect();
            // Trackpad pinches arrive as ctrl+wheel with small deltas.
            const step = event.ctrlKey ? 0.01 : 0.0015;
            zoomAt(Math.exp(-event.deltaY * step), event.clientX - rect.left, event.clientY - rect.top);
        };
        element.addEventListener("wheel", onWheel, { passive: false });
        return () => element.removeEventListener("wheel", onWheel);
    }, [zoomAt]);

    function onPointerDown(event: React.PointerEvent<HTMLDivElement>) {
        if (event.pointerType === "mouse" && event.button !== 0) {
            // Only moves the map: no click, box or ping. Tools and tokens leave these buttons alone.
            if (event.button <= 2) {
                event.currentTarget.setPointerCapture(event.pointerId);
                pointers.current.set(event.pointerId, { x: event.clientX, y: event.clientY });
                press.current = null;
                setGliding(false);
                setPanning(true);
            }
            return;
        }
        event.currentTarget.setPointerCapture(event.pointerId);
        lent.current.forEach((finger, id) => pointers.current.set(id, finger));
        lent.current.clear();
        pointers.current.set(event.pointerId, { x: event.clientX, y: event.clientY });
        setGliding(false);
        cancelHold();
        if (pointers.current.size === 1) {
            if (onLongPress && !event.shiftKey) {
                const { clientX, clientY } = event;
                holdTimer.current = window.setTimeout(() => {
                    holdTimer.current = undefined;
                    const start = press.current;
                    if (start && !start.moved) {
                        start.moved = true; // not a click any more
                        const { fx, fy } = toMap(clientX, clientY);
                        if (fx >= 0 && fx <= 1 && fy >= 0 && fy <= 1) {
                            onLongPress(fx, fy);
                        }
                    }
                }, LONG_PRESS_MS);
            }
            press.current = {
                x: event.clientX,
                y: event.clientY,
                moved: false,
                box: event.shiftKey && !!onBoxSelect,
                additive: event.shiftKey
            };
        } else {
            press.current = null; // a second finger: pinch, not a click or a box
            setBox(null);
        }
    }

    function onPointerMove(event: React.PointerEvent<HTMLDivElement>) {
        const previous = pointers.current.get(event.pointerId);
        if (!previous) {
            return;
        }
        const next = { x: event.clientX, y: event.clientY };
        const start = press.current;
        if (start && Math.hypot(next.x - start.x, next.y - start.y) > CLICK_SLOP) {
            start.moved = true;
            cancelHold();
        }

        if (start?.box) {
            const rect = event.currentTarget.getBoundingClientRect();
            setBox({ x1: start.x - rect.left, y1: start.y - rect.top, x2: next.x - rect.left, y2: next.y - rect.top });
        } else if (pointers.current.size === 1) {
            setView(current => ({ ...current, x: current.x + next.x - previous.x, y: current.y + next.y - previous.y }));
        } else if (pointers.current.size === 2) {
            // Pinch: zoom by the change in finger distance, around their midpoint, and pan with it.
            const other = [...pointers.current.entries()].find(([id]) => id !== event.pointerId)?.[1];
            if (other) {
                const rect = event.currentTarget.getBoundingClientRect();
                const before = Math.hypot(previous.x - other.x, previous.y - other.y);
                const after = Math.hypot(next.x - other.x, next.y - other.y);
                if (before > 0) {
                    zoomAt(after / before, (next.x + other.x) / 2 - rect.left, (next.y + other.y) / 2 - rect.top);
                }
                setView(current => ({ ...current, x: current.x + (next.x - previous.x) / 2, y: current.y + (next.y - previous.y) / 2 }));
            }
        }
        pointers.current.set(event.pointerId, next);
    }

    function onPointerUp(event: React.PointerEvent<HTMLDivElement>) {
        pointers.current.delete(event.pointerId);
        setPanning(false);
        cancelHold();
        const start = press.current;
        press.current = null;
        if (!start || event.type === "pointercancel") {
            setBox(null);
            return;
        }
        if (start.box && start.moved && onBoxSelect) {
            const a = toMap(start.x, start.y);
            const b = toMap(event.clientX, event.clientY);
            onBoxSelect({
                x1: Math.min(a.fx, b.fx), y1: Math.min(a.fy, b.fy),
                x2: Math.max(a.fx, b.fx), y2: Math.max(a.fy, b.fy)
            }, start.additive);
        } else if (!start.moved) {
            onBackgroundClick?.();
        }
        setBox(null);
    }

    return (
        <div
            ref={frame}
            onPointerDownCapture={event => {
                if (event.pointerType !== "mouse" && (event.target as Element).closest("[data-yields-touch]")) {
                    lent.current.set(event.pointerId, { x: event.clientX, y: event.clientY });
                }
            }}
            onPointerMoveCapture={event => {
                if (lent.current.has(event.pointerId)) {
                    lent.current.set(event.pointerId, { x: event.clientX, y: event.clientY });
                }
            }}
            onPointerUpCapture={event => lent.current.delete(event.pointerId)}
            onPointerCancelCapture={event => lent.current.delete(event.pointerId)}
            onPointerDown={onPointerDown}
            onPointerMove={onPointerMove}
            onPointerUp={onPointerUp}
            onPointerCancel={onPointerUp}
            // The right button moves the map, and a long press on touch pings.
            onContextMenu={event => event.preventDefault()}
            // The middle button would start the browser's own scrolling.
            onMouseDown={event => event.button === 1 && event.preventDefault()}
            onDoubleClick={event => {
                if (event.target !== event.currentTarget && (event.target as HTMLElement).closest("[data-token]")) {
                    return;
                }
                const rect = event.currentTarget.getBoundingClientRect();
                zoomAt(event.shiftKey ? 0.5 : 2, event.clientX - rect.left, event.clientY - rect.top);
            }}
            onDragOver={event => {
                if (onDropData && dropType && event.dataTransfer.types.includes(dropType)) {
                    event.preventDefault();
                    event.dataTransfer.dropEffect = "copy";
                }
            }}
            onDrop={event => {
                if (!onDropData || !dropType) {
                    return;
                }
                const data = event.dataTransfer.getData(dropType);
                if (data) {
                    event.preventDefault();
                    const { fx, fy } = toMap(event.clientX, event.clientY);
                    onDropData(data, fx, fy);
                }
            }}
            className={`relative h-full w-full touch-none overflow-hidden select-none ${panning ? "cursor-grabbing" : "cursor-grab active:cursor-grabbing"}`}
            role="application"
            aria-label={`Map: ${name}. Drag to pan (right-drag while a tool is on), scroll or pinch to zoom, F to fit, hold still to ping.`}
        >
            <div
                className="absolute left-0 top-0 origin-top-left"
                style={{
                    width,
                    height,
                    transform: `translate(${view.x}px, ${view.y}px) scale(${view.scale})`,
                    transition: gliding ? `transform ${GLIDE_MS}ms ease-in-out` : undefined
                }}
            >
                {image.status === "ready" && (
                    <img
                        src={image.url}
                        alt=""
                        width={width}
                        height={height}
                        draggable={false}
                        className="pointer-events-none block h-full w-full max-w-none shadow-2xl"
                    />
                )}
                {image.status === "ready" && overlay?.(view.scale)}
            </div>

            {box && (
                <div
                    className="pointer-events-none absolute border border-indigo-400 bg-indigo-400/15"
                    style={{
                        left: Math.min(box.x1, box.x2),
                        top: Math.min(box.y1, box.y2),
                        width: Math.abs(box.x2 - box.x1),
                        height: Math.abs(box.y2 - box.y1)
                    }}
                />
            )}

            {image.status === "loading" && (
                <div className="absolute inset-0 flex items-center justify-center gap-2 text-sm text-zinc-400">
                    <Loader2 size={18} className="animate-spin" /> Loading {name}…
                </div>
            )}
            {image.status === "failed" && (
                <div className="absolute inset-0 flex items-center justify-center gap-2 text-sm text-zinc-400">
                    <ImageOff size={18} /> Could not load {name}.
                </div>
            )}

            {!bare && (
                <div className="pointer-events-none absolute bottom-2 left-2 rounded bg-black/50 px-2 py-0.5 text-xs text-white">
                    {Math.round(view.scale * 100)}%
                </div>
            )}
        </div>
    );
}
