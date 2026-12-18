import { useEffect, useState } from "react";

import { getMapImage } from "../services/mapApi";

export type MapImageState =
    | { status: "loading" }
    | { status: "ready"; url: string }
    | { status: "failed" };

/**
 * Loads a map's picture with the login token and returns an object URL for <img>. The URL
 * is freed when the map changes or the component goes away. A null mapId means no map.
 */
export function useMapImage(campaignId: string, mapId: string | null): MapImageState | null {
    // Keyed by map, so switching maps shows "loading" at once without resetting state in the effect.
    const [loaded, setLoaded] = useState<{ mapId: string; state: MapImageState } | null>(null);

    useEffect(() => {
        if (mapId == null) {
            return;
        }
        let cancelled = false;
        let objectUrl: string | null = null;

        getMapImage(campaignId, mapId)
            .then(blob => {
                if (!cancelled) {
                    objectUrl = URL.createObjectURL(blob);
                    setLoaded({ mapId, state: { status: "ready", url: objectUrl } });
                }
            })
            .catch(() => {
                if (!cancelled) {
                    setLoaded({ mapId, state: { status: "failed" } });
                }
            });

        return () => {
            cancelled = true;
            if (objectUrl) {
                URL.revokeObjectURL(objectUrl);
            }
        };
    }, [campaignId, mapId]);

    if (mapId == null) {
        return null;
    }
    return loaded?.mapId === mapId ? loaded.state : { status: "loading" };
}
