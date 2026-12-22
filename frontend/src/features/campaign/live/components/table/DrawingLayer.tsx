import { memo } from "react";

import type { MapDrawing, NewDrawing } from "../../../maps/drawings/drawing";
import { isDark, linePath } from "../../../maps/drawings/drawings";
import type { MapSize } from "../../utils/grid";

/** One drawing. GMs see dashes where only they see it. */
export const Drawing = memo(function Drawing({ drawing, width, height, mask }: { drawing: NewDrawing; mask?: string } & MapSize) {
    const { color, marker, gmOnly } = drawing;
    const map = { width, height };
    const thick = drawing.size * width;
    if (drawing.text != null) {
        return (
            <text
                x={(drawing.x ?? 0) * width}
                y={(drawing.y ?? 0) * height}
                dominantBaseline="central"
                fontSize={thick}
                fontWeight={700}
                fontStyle={gmOnly ? "italic" : undefined}
                fill={color}
                opacity={gmOnly ? 0.75 : 1}
                stroke={isDark(color) ? "#ffffff" : "#000000"}
                strokeOpacity={0.75}
                strokeWidth={thick * 0.14}
                strokeLinejoin="round"
                paintOrder="stroke"
                mask={mask}
            >
                {drawing.text}
            </text>
        );
    }
    return (
        <g opacity={marker ? 0.4 : gmOnly ? 0.75 : 1} mask={mask}>
            {!!drawing.fill?.length && <path d={linePath(drawing.fill, map, true)} fill={color} fillOpacity={marker ? 1 : 0.3} fillRule="evenodd" />}
            {!!drawing.lines?.length && (
                <path
                    d={linePath(drawing.lines, map)}
                    fill="none"
                    stroke={color}
                    strokeWidth={thick}
                    strokeLinecap="round"
                    strokeLinejoin="round"
                    strokeDasharray={gmOnly ? `${thick * 2.5} ${thick * 2}` : undefined}
                />
            )}
        </g>
    );
});

interface Props extends MapSize {
    drawings: MapDrawing[];
    /** Where an eraser is going right now: an SVG mask for the drawings it takes. */
    mask?: string;
    /** Whose drawings that eraser takes; missing for everyone's. */
    maskOnly?: string;
}

/** What is drawn on the map, the oldest at the bottom. */
export const Drawings = memo(function Drawings({ drawings, width, height, mask, maskOnly }: Props) {
    return drawings.map(drawing => (
        <Drawing
            key={drawing.id}
            drawing={drawing}
            width={width}
            height={height}
            mask={maskOnly == null || drawing.username === maskOnly ? mask : undefined}
        />
    ));
});

/** For a page that only shows them. */
export default function DrawingLayer({ drawings, width, height }: { drawings: MapDrawing[] } & MapSize) {
    return drawings.length === 0 ? null : (
        <svg className="pointer-events-none absolute inset-0" width={width} height={height} role="img" aria-label="Drawings">
            <Drawings drawings={drawings} width={width} height={height} />
        </svg>
    );
}
