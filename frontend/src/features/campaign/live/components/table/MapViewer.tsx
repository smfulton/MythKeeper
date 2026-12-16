import { useCallback, useEffect, useImperativeHandle, useRef, useState, type Ref } from "react";
import { ImageOff, Loader2 } from "lucide-react";

import type { MapImageState } from "../../../maps/hooks/useMapImage";

export interface MapViewerHandle {
    fit: () => void;
    zoomBy: (factor: number) => void;
}

interface Props {
    image: MapImageState;
    /** The picture's size in pixels (from the server, so fitting works before it loads). */
    width: number;
    height: number;
    name: string;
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

/**
 * Pan and zoom a map picture: drag to pan, wheel or pinch to zoom (around the pointer),
 * and fit to the screen. Built on pointer events and a CSS transform, so it works with a
 * mouse, a pen and touch, and scales to big images without redrawing.
 */
export default function MapViewer({ image, width, height, name, ref }: Props) {
    const frame = useRef<HTMLDivElement>(null);
    const [view, setView] = useState<View>({ x: 0, y: 0, scale: 1 });
    const pointers = useRef(new Map<number, { x: number; y: number }>());
    const fitted = useRef(false);

    const fitScale = useCallback(() => {
        const box = frame.current?.getBoundingClientRect();
        if (!box || box.width === 0 || box.height === 0) {
            return 1;
        }
        return Math.min(box.width / width, box.height / height) * 0.95;
    }, [width, height]);

    const fit = useCallback(() => {
        const box = frame.current?.getBoundingClientRect();
        if (!box) {
            return;
        }
        const scale = fitScale();
        setView({ scale, x: (box.width - width * scale) / 2, y: (box.height - height * scale) / 2 });
    }, [fitScale, width, height]);

    /** Zooms by a factor, keeping the screen point (px, py) still. */
    const zoomAt = useCallback((factor: number, px?: number, py?: number) => {
        const box = frame.current?.getBoundingClientRect();
        if (!box) {
            return;
        }
        const minScale = fitScale() * MIN_FIT_FRACTION;
        const cx = px ?? box.width / 2;
        const cy = py ?? box.height / 2;
        setView(current => {
            const scale = Math.min(MAX_SCALE, Math.max(minScale, current.scale * factor));
            const applied = scale / current.scale;
            return { scale, x: cx - (cx - current.x) * applied, y: cy - (cy - current.y) * applied };
        });
    }, [fitScale]);

    useImperativeHandle(ref, () => ({ fit, zoomBy: factor => zoomAt(factor) }), [fit, zoomAt]);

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
            const box = element.getBoundingClientRect();
            // Trackpad pinches arrive as ctrl+wheel with small deltas.
            const step = event.ctrlKey ? 0.01 : 0.0015;
            zoomAt(Math.exp(-event.deltaY * step), event.clientX - box.left, event.clientY - box.top);
        };
        element.addEventListener("wheel", onWheel, { passive: false });
        return () => element.removeEventListener("wheel", onWheel);
    }, [zoomAt]);

    function onPointerDown(event: React.PointerEvent<HTMLDivElement>) {
        if (event.button !== 0 && event.pointerType === "mouse") {
            return;
        }
        event.currentTarget.setPointerCapture(event.pointerId);
        pointers.current.set(event.pointerId, { x: event.clientX, y: event.clientY });
    }

    function onPointerMove(event: React.PointerEvent<HTMLDivElement>) {
        const previous = pointers.current.get(event.pointerId);
        if (!previous) {
            return;
        }
        const next = { x: event.clientX, y: event.clientY };

        if (pointers.current.size === 1) {
            setView(current => ({ ...current, x: current.x + next.x - previous.x, y: current.y + next.y - previous.y }));
        } else if (pointers.current.size === 2) {
            // Pinch: zoom by the change in finger distance, around their midpoint, and pan with it.
            const other = [...pointers.current.entries()].find(([id]) => id !== event.pointerId)?.[1];
            if (other) {
                const box = event.currentTarget.getBoundingClientRect();
                const before = Math.hypot(previous.x - other.x, previous.y - other.y);
                const after = Math.hypot(next.x - other.x, next.y - other.y);
                if (before > 0) {
                    zoomAt(after / before, (next.x + other.x) / 2 - box.left, (next.y + other.y) / 2 - box.top);
                }
                setView(current => ({ ...current, x: current.x + (next.x - previous.x) / 2, y: current.y + (next.y - previous.y) / 2 }));
            }
        }
        pointers.current.set(event.pointerId, next);
    }

    function onPointerUp(event: React.PointerEvent<HTMLDivElement>) {
        pointers.current.delete(event.pointerId);
    }

    return (
        <div
            ref={frame}
            onPointerDown={onPointerDown}
            onPointerMove={onPointerMove}
            onPointerUp={onPointerUp}
            onPointerCancel={onPointerUp}
            onDoubleClick={event => {
                const box = event.currentTarget.getBoundingClientRect();
                zoomAt(event.shiftKey ? 0.5 : 2, event.clientX - box.left, event.clientY - box.top);
            }}
            className="relative h-full w-full cursor-grab touch-none overflow-hidden select-none active:cursor-grabbing"
            role="img"
            aria-label={`Map: ${name}. Drag to pan, scroll or pinch to zoom, F to fit.`}
        >
            <div
                className="absolute left-0 top-0 origin-top-left"
                style={{
                    width,
                    height,
                    transform: `translate(${view.x}px, ${view.y}px) scale(${view.scale})`
                }}
            >
                {image.status === "ready" && (
                    <img
                        src={image.url}
                        alt=""
                        width={width}
                        height={height}
                        draggable={false}
                        className="block h-full w-full max-w-none shadow-2xl"
                    />
                )}
            </div>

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

            <div className="pointer-events-none absolute bottom-2 left-2 rounded bg-black/50 px-2 py-0.5 text-xs text-white">
                {Math.round(view.scale * 100)}%
            </div>
        </div>
    );
}
