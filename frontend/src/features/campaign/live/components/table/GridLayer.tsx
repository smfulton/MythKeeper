import { memo } from "react";

import type { MapGrid } from "../../../maps/types/map";

interface Props {
    grid: MapGrid;
    width: number;
    height: number;
    scale: number;
}

/** The grid's lines, dark with a light edge so they show on any picture. */
function GridLayer({ grid, width, height, scale }: Props) {
    let path = "";
    for (let x = grid.offsetX % grid.cell; x <= width; x += grid.cell) {
        path += `M${x} 0V${height}`;
    }
    for (let y = grid.offsetY % grid.cell; y <= height; y += grid.cell) {
        path += `M0 ${y}H${width}`;
    }
    return (
        <svg className="pointer-events-none absolute inset-0" width={width} height={height} aria-hidden>
            <path d={path} stroke="#ffffff" strokeOpacity={0.25} strokeWidth={2.5 / scale} fill="none" />
            <path d={path} stroke="#000000" strokeOpacity={0.5} strokeWidth={1 / scale} fill="none" />
        </svg>
    );
}

export default memo(GridLayer);
