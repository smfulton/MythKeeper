import { useCallback, useEffect, useState } from "react";

import { getErrorMessage } from "../../../../api/client";
import { getSafetyTopics } from "../services/safetyApi";
import type { SafetyTopic } from "../types/safety";

export interface SafetyTopics {
    /** Null until they have loaded. */
    topics: SafetyTopic[] | null;
    error: string;
    reload: () => void;
}

/** The campaign's lines and veils; loaded again whenever {@code version} changes. */
export function useSafetyTopics(campaignId: string, version: number): SafetyTopics {
    const [topics, setTopics] = useState<SafetyTopic[] | null>(null);
    const [error, setError] = useState("");
    const [reloadKey, setReloadKey] = useState(0);

    useEffect(() => {
        let cancelled = false;
        getSafetyTopics(campaignId)
            .then(list => {
                if (!cancelled) {
                    setTopics(list);
                    setError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load the lines and veils."));
                }
            });
        return () => {
            cancelled = true;
        };
    }, [campaignId, version, reloadKey]);

    const reload = useCallback(() => setReloadKey(key => key + 1), []);

    return { topics, error, reload };
}
