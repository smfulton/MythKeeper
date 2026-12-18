import { useState } from "react";

import type { MapPoint } from "../../utils/grid";

interface Props {
    width: number;
    height: number;
    scale: number;
    onBox: (a: MapPoint, b: MapPoint) => void;
}

/** GM: a box drawn over the picture's own squares, to fit the grid to them. */
export default function FitLayer({ width, height, scale, onBox }: Props) {
    const [box, setBox] = useState<{ a: MapPoint; b: MapPoint } | null>(null);

    function pointAt(event: React.PointerEvent<SVGSVGElement>): MapPoint {
        const rect = event.currentTarget.getBoundingClientRect();
        return {
            x: Math.min(1, Math.max(0, (event.clientX - rect.left) / rect.width)),
            y: Math.min(1, Math.max(0, (event.clientY - rect.top) / rect.height))
        };
    }

    return (
        <svg
            className="absolute inset-0 cursor-crosshair touch-none"
            style={{ zIndex: 26 }}
            width={width}
            height={height}
            role="img"
            aria-label="Draw a box over the map's squares"
            onPointerDown={event => {
                if (event.button === 0) {
                    event.stopPropagation();
                    event.currentTarget.setPointerCapture(event.pointerId);
                    const a = pointAt(event);
                    setBox({ a, b: a });
                }
            }}
            onPointerMove={event => {
                if (box) {
                    event.stopPropagation();
                    setBox({ a: box.a, b: pointAt(event) });
                }
            }}
            onPointerUp={event => {
                if (box) {
                    event.stopPropagation();
                    setBox(null);
                    onBox(box.a, pointAt(event));
                }
            }}
            onPointerCancel={() => setBox(null)}
            onDoubleClick={event => event.stopPropagation()}
        >
            <rect width={width} height={height} fill="transparent" />
            {box && (
                <rect
                    x={Math.min(box.a.x, box.b.x) * width}
                    y={Math.min(box.a.y, box.b.y) * height}
                    width={Math.abs(box.a.x - box.b.x) * width}
                    height={Math.abs(box.a.y - box.b.y) * height}
                    fill="#6366f1"
                    fillOpacity={0.2}
                    stroke="#6366f1"
                    strokeWidth={2 / scale}
                />
            )}
        </svg>
    );
}
