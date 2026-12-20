import { useCallback, useEffect, useState } from "react";

import { getErrorMessage } from "../../../../api/client";
import { getSchedule } from "../services/scheduleApi";
import type { Schedule } from "../types/schedule";

export interface ScheduleData {
    /** Null until it has loaded. */
    schedule: Schedule | null;
    /** When it was loaded: what is past and what isn't. */
    loadedAt: number;
    error: string;
    reload: () => void;
}

/** The planned sessions and open polls; loaded again whenever {@code version} changes. */
export function useSchedule(campaignId: string, version: number): ScheduleData {
    const [schedule, setSchedule] = useState<Schedule | null>(null);
    const [loadedAt, setLoadedAt] = useState(0);
    const [error, setError] = useState("");
    const [reloadKey, setReloadKey] = useState(0);

    useEffect(() => {
        let cancelled = false;
        getSchedule(campaignId)
            .then(data => {
                if (!cancelled) {
                    setSchedule(data);
                    setLoadedAt(Date.now());
                    setError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load the schedule."));
                }
            });
        return () => {
            cancelled = true;
        };
    }, [campaignId, version, reloadKey]);

    const reload = useCallback(() => setReloadKey(key => key + 1), []);

    return { schedule, loadedAt, error, reload };
}
