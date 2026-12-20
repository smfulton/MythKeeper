import { useCallback, useEffect, useState } from "react";

import { getErrorMessage } from "../../../../api/client";
import { getHandouts } from "../services/handoutApi";
import type { HandoutResponse } from "../types/handout";
import { readSeen } from "../utils/handouts";

export interface Handouts {
    /** Null until they have loaded. */
    handouts: HandoutResponse[] | null;
    error: string;
    reload: () => void;
    /** Opened before, in this browser. */
    seen: ReadonlySet<string>;
    markSeen: (id: string) => void;
}

/** The campaign's handouts as this user may see them; loaded again whenever {@code version} changes. */
export function useHandouts(campaignId: string, username: string, version: number): Handouts {
    const [handouts, setHandouts] = useState<HandoutResponse[] | null>(null);
    const [error, setError] = useState("");
    const [reloadKey, setReloadKey] = useState(0);

    const seenKey = `mk.handouts.seen.${campaignId}.${username}`;
    const [seen, setSeen] = useState(() => readSeen(localStorage.getItem(seenKey)));

    useEffect(() => {
        let cancelled = false;
        getHandouts(campaignId)
            .then(list => {
                if (!cancelled) {
                    setHandouts(list);
                    setError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load the handouts."));
                }
            });
        return () => {
            cancelled = true;
        };
    }, [campaignId, version, reloadKey]);

    const reload = useCallback(() => setReloadKey(key => key + 1), []);

    function markSeen(id: string) {
        if (!seen.has(id)) {
            const next = new Set([...seen, id]);
            setSeen(next);
            localStorage.setItem(seenKey, JSON.stringify([...next]));
        }
    }

    return { handouts, error, reload, seen, markSeen };
}
