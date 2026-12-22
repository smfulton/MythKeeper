import { useState } from "react";
import { ChevronDown, ChevronUp, Circle, Eraser, Eye, EyeOff, Highlighter, MoveUpRight, Pencil, Redo2, Slash, Square, Trash2, Type, Undo2, X } from "lucide-react";

import type { DrawSettings, DrawTool, MapDrawing } from "../../../maps/drawings/drawing";
import { artistsOf, DRAW_COLORS, SIZE_NAMES } from "../../../maps/drawings/drawings";

interface Props {
    settings: DrawSettings;
    onSettings: (settings: DrawSettings) => void;
    drawings: MapDrawing[];
    isGm: boolean;
    myUsername?: string;
    /** Whether players may draw. */
    playersDraw: boolean;
    onPlayersDraw: (allowed: boolean) => void;
    hasGrid: boolean;
    /** Put away on this screen only. */
    hidden: boolean;
    onHidden: (hidden: boolean) => void;
    canUndo: boolean;
    canRedo: boolean;
    onReplay: (step: "undo" | "redo") => void;
    /** One person's, or everyone's with null. */
    onClear: (username: string | null) => void;
    onShow: () => void;
    onClose: () => void;
}

const TOOLS: { tool: DrawTool; label: string; icon: typeof Pencil }[] = [
    { tool: "PEN", label: "Pen", icon: Pencil },
    { tool: "MARKER", label: "Highlighter", icon: Highlighter },
    { tool: "LINE", label: "Line", icon: Slash },
    { tool: "ARROW", label: "Arrow", icon: MoveUpRight },
    { tool: "RECTANGLE", label: "Rectangle", icon: Square },
    { tool: "ELLIPSE", label: "Circle", icon: Circle },
    { tool: "TEXT", label: "Text", icon: Type },
    { tool: "ERASER", label: "Eraser ( E )", icon: Eraser }
];

const plain = "hover:bg-zinc-100 dark:hover:bg-zinc-800";
const chosen = "bg-indigo-600 text-white hover:bg-indigo-500";
const box = "flex items-center justify-center rounded border border-zinc-300 disabled:opacity-40 dark:border-zinc-700";
const button = `${box} flex-1 gap-1 px-2 py-1`;
const SHAPES: (DrawTool | null)[] = ["LINE", "ARROW", "RECTANGLE", "ELLIPSE"];

function hint(tool: DrawTool | null, isGm: boolean, onlyMine: boolean, touch: boolean): string {
    switch (tool) {
        case null: return "Pick a tool, then drag on the map.";
        case "TEXT": return `${touch ? "Tap" : "Press"} where the text goes, write, then Enter.`;
        case "ERASER": return isGm && !onlyMine ? "Rubs out what is under it, whoever drew it." : "Rubs out what is under it. It only takes what you drew.";
        case "PEN": case "MARKER": return `Drag to draw.${touch ? "" : " Hold Shift for a straight line."}`;
        case "LINE": case "ARROW": return `Drag to draw.${touch ? "" : " Hold Shift to keep it level, upright or at 45°."}`;
        default: return `Drag to draw.${touch ? "" : " Hold Shift for equal sides."}`;
    }
}

/** The drawing tools. Small on phones, where the map needs the room; the arrow opens the rest. */
export default function DrawPanel(props: Props) {
    const { settings, onSettings, drawings, isGm, myUsername, playersDraw, hasGrid, hidden, canUndo, canRedo, onReplay, onClear, onClose } = props;
    const [small, setSmall] = useState(() => window.innerWidth < 768);
    /** No keys to hold and no right button. */
    const [touch] = useState(() => window.matchMedia("(pointer: coarse)").matches);
    const { tool } = settings;
    const mayDraw = isGm || playersDraw;
    const artists = artistsOf(drawings);
    const secret = isGm ? drawings.filter(drawing => drawing.gmOnly).length : 0;
    const mine = drawings.some(drawing => drawing.username === myUsername);
    const change = (next: Partial<DrawSettings>) => onSettings({ ...settings, ...next });
    const toggle = (active: boolean) => `${button} ${active ? chosen : plain}`;
    /** Who else draws in it, so that two people don't take the same one by accident. */
    const usedBy = (color: string) => artists.filter(artist => artist.username !== myUsername && artist.colors[0] === color).map(artist => artist.name);

    return (
        <section
            aria-label="Drawing tools"
            className={`absolute left-2 top-2 z-30 max-h-[calc(100%-1rem)] space-y-2 overflow-y-auto rounded-lg border border-zinc-200 bg-white p-2 text-xs text-zinc-600 shadow-xl dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-300 ${small ? "w-44" : "w-64"}`}
        >
            <div className="flex items-center gap-1">
                <h2 className="mr-auto text-sm font-semibold text-zinc-900 dark:text-zinc-100">Draw</h2>
                <button type="button" onClick={() => onReplay("undo")} disabled={!canUndo} aria-label="Undo ( Ctrl+Z )" title="Undo my last stroke or erasing ( Ctrl+Z )" className={`rounded p-1 disabled:opacity-30 ${plain}`}>
                    <Undo2 size={15} />
                </button>
                <button type="button" onClick={() => onReplay("redo")} disabled={!canRedo} aria-label="Redo ( Ctrl+Y )" title="Redo ( Ctrl+Y )" className={`rounded p-1 disabled:opacity-30 ${plain}`}>
                    <Redo2 size={15} />
                </button>
                <button type="button" onClick={() => setSmall(!small)} aria-expanded={!small} aria-label={small ? "More drawing options" : "Fewer drawing options"} title={small ? "Colors and more" : "Smaller"} className={`flex items-center gap-1 rounded p-1 ${plain}`}>
                    {small && <span className="h-3.5 w-3.5 rounded-full border border-zinc-400" style={{ background: settings.color }} />}
                    {small ? <ChevronDown size={15} /> : <ChevronUp size={15} />}
                </button>
                <button type="button" onClick={onClose} aria-label="Close" title="Put the drawing tools away ( D )" className={`rounded p-1 ${plain}`}>
                    <X size={15} />
                </button>
            </div>

            <div className="grid grid-cols-4 gap-1" role="group" aria-label="Tool">
                {TOOLS.map(({ tool: option, label, icon: Icon }) => (
                    <button
                        key={option}
                        type="button"
                        aria-pressed={tool === option}
                        aria-label={label}
                        title={label}
                        disabled={!mayDraw && option !== "ERASER"}
                        onClick={() => change({ tool: tool === option ? null : option })}
                        className={`${box} h-8 ${tool === option ? chosen : plain}`}
                    >
                        <Icon size={16} />
                    </button>
                ))}
            </div>
            {!mayDraw && <p>Your GM turned drawing off for players. You can still erase what you drew.</p>}

            {!small && (
                <>
                    <div className="flex gap-1" role="group" aria-label="Size">
                        {SIZE_NAMES.map((name, size) => (
                            <button key={name} type="button" aria-pressed={settings.size === size} aria-label={name} title={name} onClick={() => change({ size })} className={`${box} h-7 flex-1 ${settings.size === size ? chosen : plain}`}>
                                <span className="rounded-full bg-current" style={{ width: 4 + size * 4, height: 4 + size * 4 }} />
                            </button>
                        ))}
                    </div>

                    {mayDraw && tool !== "ERASER" && (
                        <div className="grid grid-cols-7 gap-1.5" role="group" aria-label="Color">
                            {DRAW_COLORS.map(({ color, name }) => {
                                const others = usedBy(color);
                                return (
                                    <button
                                        key={color}
                                        type="button"
                                        aria-pressed={settings.color === color}
                                        aria-label={others.length > 0 ? `${name}, used by ${others.join(", ")}` : name}
                                        title={others.length > 0 ? `${name}: ${others.join(", ")} draws in it` : name}
                                        onClick={() => change({ color })}
                                        className={`flex aspect-square items-center justify-center rounded-full border border-zinc-400 text-[10px] font-bold ${settings.color === color ? "ring-2 ring-indigo-500 ring-offset-2 ring-offset-white dark:ring-offset-zinc-950" : ""}`}
                                        style={{ background: color }}
                                    >
                                        {others.length > 0 && <span className="rounded-full bg-black/70 px-1 leading-tight text-white">{others[0][0].toUpperCase()}</span>}
                                    </button>
                                );
                            })}
                            <label
                                title="Any other color"
                                className={`relative aspect-square cursor-pointer rounded-full border border-zinc-400 ${DRAW_COLORS.every(({ color }) => color !== settings.color) ? "ring-2 ring-indigo-500 ring-offset-2 ring-offset-white dark:ring-offset-zinc-950" : ""}`}
                                style={{ background: "conic-gradient(red, yellow, lime, cyan, blue, magenta, red)" }}
                            >
                                <input type="color" aria-label="Any other color" value={settings.color} onChange={event => change({ color: event.target.value })} className="absolute inset-0 h-full w-full cursor-pointer opacity-0" />
                            </label>
                        </div>
                    )}

                    {(tool === "RECTANGLE" || tool === "ELLIPSE") && (
                        <label className="flex items-center gap-2">
                            <input type="checkbox" checked={settings.filled} onChange={event => change({ filled: event.target.checked })} /> Fill it in
                        </label>
                    )}
                    {hasGrid && SHAPES.includes(tool) && (
                        <label className="flex items-center gap-2">
                            <input type="checkbox" checked={settings.snap} onChange={event => change({ snap: event.target.checked })} /> Snap to the grid
                        </label>
                    )}
                    {isGm && tool === "ERASER" && (
                        <div className="flex gap-1" role="group" aria-label="Whose drawings">
                            <button type="button" aria-pressed={!settings.onlyMine} onClick={() => change({ onlyMine: false })} className={toggle(!settings.onlyMine)}>Everyone's</button>
                            <button type="button" aria-pressed={settings.onlyMine} onClick={() => change({ onlyMine: true })} className={toggle(settings.onlyMine)}>Only mine</button>
                        </div>
                    )}
                    {isGm && tool !== "ERASER" && (
                        <div className="flex gap-1" role="group" aria-label="Who sees what I draw">
                            <button type="button" aria-pressed={!settings.gmOnly} onClick={() => change({ gmOnly: false })} className={toggle(!settings.gmOnly)}><Eye size={13} /> Everyone</button>
                            <button type="button" aria-pressed={settings.gmOnly} onClick={() => change({ gmOnly: true })} className={toggle(settings.gmOnly)}><EyeOff size={13} /> Only GMs</button>
                        </div>
                    )}
                    <p>{hint(tool, isGm, settings.onlyMine, touch)}{!tool ? "" : touch ? " Two fingers move and zoom the map." : " Right-drag moves the map."}</p>

                    {secret > 0 && (
                        <button type="button" onClick={props.onShow} className={`${button} ${plain} w-full`}>
                            <Eye size={13} /> Show players the {secret === 1 ? "GM-only drawing" : `${secret} GM-only drawings`}
                        </button>
                    )}

                    {artists.length > 0 && (
                        <ul aria-label="Who drew here" className="max-h-32 space-y-0.5 overflow-y-auto border-t border-zinc-200 pt-2 dark:border-zinc-800">
                            {artists.map(artist => (
                                <li key={artist.username ?? ""} className="flex min-h-6 items-center gap-1.5">
                                    <span className="flex -space-x-1">
                                        {artist.colors.slice(0, 3).map(color => <span key={color} className="h-3 w-3 rounded-full border border-zinc-400" style={{ background: color }} />)}
                                    </span>
                                    <span className="min-w-0 flex-1 truncate">{artist.username === myUsername ? "You" : artist.name}</span>
                                    <span className="text-zinc-400">{artist.count}</span>
                                    {isGm && artist.username && artist.username !== myUsername && (
                                        <button type="button" onClick={() => onClear(artist.username!)} aria-label={`Erase everything ${artist.name} drew`} title={`Erase everything ${artist.name} drew`} className={`rounded p-1 ${plain}`}>
                                            <Trash2 size={13} />
                                        </button>
                                    )}
                                </li>
                            ))}
                        </ul>
                    )}

                    <div className="flex gap-1">
                        <button type="button" onClick={() => myUsername && onClear(myUsername)} disabled={!mine} className={`${button} ${plain}`}>Erase all mine</button>
                        {isGm && <button type="button" onClick={() => onClear(null)} disabled={drawings.length === 0} className={`${button} ${plain}`}>Erase everything</button>}
                    </div>
                    <label className="flex items-center gap-2">
                        <input type="checkbox" checked={hidden} onChange={event => props.onHidden(event.target.checked)} /> Hide drawings on my screen
                    </label>
                    {isGm && (
                        <label className="flex items-center gap-2">
                            <input type="checkbox" checked={playersDraw} onChange={event => props.onPlayersDraw(event.target.checked)} /> Players may draw
                        </label>
                    )}
                </>
            )}
        </section>
    );
}
