/** Something drawn or written on a map. Places are fractions (0..1) of the picture. */
export interface MapDrawing {
    id: string;
    /** Who drew it; missing when their account is gone. */
    username?: string;
    name?: string;
    color: string;
    /** How thick the line, or how high the text is: a fraction of the map's width. */
    size: number;
    /** See-through, like a highlighter. */
    marker: boolean;
    gmOnly: boolean;
    /** Each line is x, y, x, y, ...; a single point is a dot. */
    lines?: number[][];
    /** Closed outlines, the same way; where two overlap is a hole. */
    fill?: number[][];
    /** Instead of lines: words that start at x, y (the middle of their height). */
    text?: string;
    x?: number;
    y?: number;
    /** The higher one is newer. */
    version: number;
}

export type NewDrawing = Omit<MapDrawing, "id" | "username" | "name" | "version">;

export interface DrawingChange {
    drawings: MapDrawing[];
    removed: { id: string; version: number }[];
    /** Only in the answer to my own change. */
    canUndo?: boolean;
    canRedo?: boolean;
}

export interface MapDrawings {
    drawings: MapDrawing[];
    playersDraw: boolean;
    canUndo: boolean;
    canRedo: boolean;
}

/** One go of the eraser. */
export interface EraserStroke {
    points: number[];
    /** A fraction of the map's width. */
    radius: number;
    onlyMine: boolean;
}

export type DrawTool = "PEN" | "MARKER" | "LINE" | "ARROW" | "RECTANGLE" | "ELLIPSE" | "TEXT" | "ERASER";

/** What the next drag on the map draws. */
export interface DrawSettings {
    /** Null: dragging moves the map as usual. */
    tool: DrawTool | null;
    color: string;
    /** Which of the four sizes. */
    size: number;
    filled: boolean;
    snap: boolean;
    gmOnly: boolean;
    /** GMs: the eraser leaves what others drew. */
    onlyMine: boolean;
}
