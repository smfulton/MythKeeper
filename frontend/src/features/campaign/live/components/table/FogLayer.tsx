import { memo, useLayoutEffect, useRef } from "react";

import type { MapFog } from "../../../maps/types/map";
import { revealedCells } from "../../utils/fog";

interface Props {
    fog: MapFog;
    width: number;
    height: number;
    /** GMs look through the fog; for players it covers the picture. */
    seeThrough: boolean;
}

/** The fog of war over the picture, below the grid and the tokens. */
function FogLayer({ fog, width, height, seeThrough }: Props) {
    const canvas = useRef<HTMLCanvasElement>(null);

    // Before the browser paints, so players never see a flash of what is hidden.
    useLayoutEffect(() => {
        const context = canvas.current?.getContext("2d");
        if (!context) {
            return;
        }
        const cells = revealedCells(fog);
        const picture = context.createImageData(fog.cols, fog.rows);
        for (let i = 0; i < cells.length; i++) {
            picture.data.set([9, 9, 14, cells[i] ? 0 : 255], i * 4);
        }
        context.putImageData(picture, 0, 0);
    }, [fog]);

    return (
        <canvas
            ref={canvas}
            width={fog.cols}
            height={fog.rows}
            className="pointer-events-none absolute inset-0"
            style={{
                width,
                height,
                opacity: seeThrough ? 0.55 : 1,
                // The picture's smoothed edge would show around the cover as a thin coloured line.
                outline: seeThrough ? undefined : `${Math.max(width, height) / 400}px solid rgb(9 9 14)`
            }}
            aria-hidden
        />
    );
}

export default memo(FogLayer);
