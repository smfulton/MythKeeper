import { useEffect, useRef, useState } from "react";

import type { DrawingChange, EraserStroke, MapDrawings, NewDrawing } from "./drawing";
import { addDrawing, clearDrawings, eraseDrawings, getDrawings, letPlayersDraw, replayDrawing, showDrawings } from "./drawingApi";
import { applyChange, type DrawingBoard } from "./drawings";

interface Loaded extends DrawingBoard, Omit<MapDrawings, "drawings"> {
    mapId: string;
}

/** The drawings of the map on screen: loaded again when the map or the version changes, and kept up to date by events. */
export function useMapDrawings(campaignId: string, mapId: string | null, version: number, onError: (error: unknown, fallback: string) => void) {
    const [loaded, setLoaded] = useState<Loaded | null>(null);
    const [again, setAgain] = useState(0);
    // Undoing twice quickly must not cross with a stroke that is still on its way.
    const queue = useRef<Promise<unknown>>(Promise.resolve());

    useEffect(() => {
        if (mapId == null) {
            return;
        }
        let cancelled = false;
        getDrawings(campaignId, mapId)
            .then(({ drawings, ...rest }) => {
                if (!cancelled) {
                    setLoaded({ mapId, drawings, gone: {}, ...rest });
                }
            })
            .catch(() => {
                // The map without its drawings; the next change or reconnect loads them again.
            });
        return () => {
            cancelled = true;
        };
    }, [campaignId, mapId, version, again]);

    const current = loaded?.mapId === mapId ? loaded : null;

    /** A change from an event, or the answer to mine. */
    function apply(changedMap: string, change: DrawingChange) {
        setLoaded(before => before?.mapId !== changedMap ? before : {
            ...before,
            ...applyChange(before, change),
            canUndo: change.canUndo ?? before.canUndo,
            canRedo: change.canRedo ?? before.canRedo
        });
    }

    /** Resolves once the map shows it, or it failed. */
    function run(fallback: string, action: (mapId: string) => Promise<DrawingChange>): Promise<void> {
        if (mapId == null) {
            return Promise.resolve();
        }
        const next = queue.current.then(async () => {
            try {
                apply(mapId, await action(mapId));
            } catch (error) {
                onError(error, fallback);
            }
        });
        queue.current = next;
        return next;
    }

    return {
        drawings: current?.drawings ?? [],
        playersDraw: current?.playersDraw ?? true,
        canUndo: current?.canUndo ?? false,
        canRedo: current?.canRedo ?? false,
        apply,
        reload: () => setAgain(key => key + 1),
        add: (drawing: NewDrawing) => run("Could not draw that.", id => addDrawing(campaignId, id, drawing)),
        erase: (stroke: EraserStroke) => run("Could not erase that.", id => eraseDrawings(campaignId, id, stroke)),
        clear: (username: string | null) => run("Could not erase those.", id => clearDrawings(campaignId, id, username)),
        replay: (step: "undo" | "redo") => run(`Could not ${step} that.`, id => replayDrawing(campaignId, id, step)),
        show: () => run("Could not show those.", id => showDrawings(campaignId, id)),
        setPlayersDraw: async (allowed: boolean) => {
            try {
                await letPlayersDraw(campaignId, allowed);
                setLoaded(before => before && { ...before, playersDraw: allowed });
            } catch (error) {
                onError(error, "Could not change that.");
            }
        }
    };
}
