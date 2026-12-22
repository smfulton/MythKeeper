import { Brush, Cloud, CloudOff, Eye, EyeOff, RectangleHorizontal, X } from "lucide-react";

import type { FogStroke } from "../../../maps/types/map";

/** What the GM's next drag on the map does; no shape means dragging moves the map as usual. */
export interface FogTool {
    shape: FogStroke["shape"] | null;
    reveal: boolean;
    /** The brush's radius, as a fraction of the map's width. */
    radius: number;
}

interface Props {
    enabled: boolean;
    tool: FogTool;
    onTool: (tool: FogTool) => void;
    busy: boolean;
    onEnable: (enabled: boolean) => void;
    onFill: (reveal: boolean) => void;
    onClose: () => void;
}

const button = "flex flex-1 items-center justify-center gap-1 rounded border border-zinc-300 px-2 py-1 disabled:opacity-40 dark:border-zinc-700";
const plain = "hover:bg-zinc-100 dark:hover:bg-zinc-800";
const chosen = "bg-indigo-600 text-white hover:bg-indigo-500";

/** GM: turns the map's fog on or off and picks the tool that reveals and hides areas. Every change counts at once. */
export default function FogPanel({ enabled, tool, onTool, busy, onEnable, onFill, onClose }: Props) {
    const toggle = (active: boolean) => `${button} ${active ? chosen : plain}`;
    const pick = (shape: FogStroke["shape"]) => onTool({ ...tool, shape: tool.shape === shape ? null : shape });

    return (
        <section
            aria-label="Fog of war"
            className="absolute left-2 top-2 z-30 w-60 space-y-2 rounded-lg border border-zinc-200 bg-white p-3 text-xs text-zinc-600 shadow-xl dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-300"
        >
            <div className="flex items-center justify-between">
                <h2 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100">Fog of war</h2>
                <button type="button" onClick={onClose} aria-label="Close" className={`rounded p-0.5 ${plain}`}>
                    <X size={15} />
                </button>
            </div>

            {enabled ? (
                <>
                    <div className="flex gap-1" role="group" aria-label="Reveal or hide">
                        <button type="button" aria-pressed={tool.reveal} onClick={() => onTool({ ...tool, reveal: true })} className={toggle(tool.reveal)}>
                            <Eye size={13} /> Reveal
                        </button>
                        <button type="button" aria-pressed={!tool.reveal} onClick={() => onTool({ ...tool, reveal: false })} className={toggle(!tool.reveal)}>
                            <EyeOff size={13} /> Hide
                        </button>
                    </div>
                    <div className="flex gap-1" role="group" aria-label="Tool">
                        <button type="button" aria-pressed={tool.shape === "RECTANGLE"} onClick={() => pick("RECTANGLE")} className={toggle(tool.shape === "RECTANGLE")}>
                            <RectangleHorizontal size={13} /> Rectangle
                        </button>
                        <button type="button" aria-pressed={tool.shape === "BRUSH"} onClick={() => pick("BRUSH")} className={toggle(tool.shape === "BRUSH")}>
                            <Brush size={13} /> Brush
                        </button>
                    </div>
                    {tool.shape === "BRUSH" && (
                        <label className="flex items-center gap-2">
                            Size
                            <input
                                type="range"
                                min={0.005}
                                max={0.15}
                                step={0.005}
                                value={tool.radius}
                                onChange={event => onTool({ ...tool, radius: Number(event.target.value) })}
                                className="min-w-0 flex-1"
                            />
                        </label>
                    )}
                    <p>{tool.shape
                        ? `Drag on the map to ${tool.reveal ? "reveal" : "hide"}. Right-drag, or press the tool again (or Esc), to move the map.`
                        : "Pick a tool, then drag on the map."}</p>
                    <div className="flex gap-1">
                        <button type="button" onClick={() => onFill(true)} disabled={busy} className={`${button} ${plain}`}>Reveal all</button>
                        <button type="button" onClick={() => onFill(false)} disabled={busy} className={`${button} ${plain}`}>Hide all</button>
                    </div>
                    <p>Players don't see tokens in the fog, except their own character.</p>
                    <button type="button" onClick={() => onEnable(false)} disabled={busy} className={`${button} ${plain} w-full`}>
                        <CloudOff size={13} /> Turn fog off
                    </button>
                </>
            ) : (
                <>
                    <p>Players see the whole map. With fog, they see only what you reveal; it starts hidden, or as you left it.</p>
                    <button type="button" onClick={() => onEnable(true)} disabled={busy} className={`${button} ${chosen} w-full`}>
                        <Cloud size={13} /> Turn fog on
                    </button>
                </>
            )}
        </section>
    );
}
