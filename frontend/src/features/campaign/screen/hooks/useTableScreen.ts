import { useCallback, useEffect, useState } from "react";

import { getTableScreen, type TableScreen } from "../services/tableScreenApi";

export interface TableScreenControl {
    /** Null until it has loaded, and for players. */
    screen: TableScreen | null;
    /** What the server answered to a change. */
    setScreen: (screen: TableScreen) => void;
    reload: () => void;
}

/** GMs: the campaign's table screen; loaded again whenever {@code version} changes. */
export function useTableScreen(campaignId: string, enabled: boolean, version: number): TableScreenControl {
    const [screen, setScreen] = useState<TableScreen | null>(null);
    const [reloadKey, setReloadKey] = useState(0);

    useEffect(() => {
        if (!enabled) {
            return;
        }
        let cancelled = false;
        getTableScreen(campaignId)
            .then(loaded => {
                if (!cancelled) {
                    setScreen(loaded);
                }
            })
            .catch(() => {
                // Its window tries again; the rest of the table works without it.
            });
        return () => {
            cancelled = true;
        };
    }, [campaignId, enabled, version, reloadKey]);

    const reload = useCallback(() => setReloadKey(key => key + 1), []);
    return { screen, setScreen, reload };
}
