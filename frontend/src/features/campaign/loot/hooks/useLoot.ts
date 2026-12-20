import { useEffect, useState } from "react";

import { getErrorMessage } from "../../../../api/client";
import { getLoot } from "../services/lootApi";
import type { Loot } from "../types/loot";

export interface LootData {
    /** Null until it has loaded. */
    loot: Loot | null;
    error: string;
    busy: boolean;
    /** Makes a change and shows what it answers. False if it was refused; then the loot loads again, as someone else was often first. */
    act: (change: () => Promise<Loot>, failed: string) => Promise<boolean>;
}

/** The party's loot; loaded again whenever {@code version} changes. */
export function useLoot(campaignId: string, version: string): LootData {
    const [loot, setLoot] = useState<Loot | null>(null);
    const [loadError, setLoadError] = useState("");
    const [actionError, setActionError] = useState("");
    const [busy, setBusy] = useState(false);
    const [reloadKey, setReloadKey] = useState(0);

    useEffect(() => {
        let cancelled = false;
        getLoot(campaignId)
            .then(data => {
                if (!cancelled) {
                    setLoot(data);
                    setLoadError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setLoadError(getErrorMessage(err, "Could not load the loot."));
                }
            });
        return () => {
            cancelled = true;
        };
    }, [campaignId, version, reloadKey]);

    async function act(change: () => Promise<Loot>, failed: string) {
        setBusy(true);
        setActionError("");
        try {
            setLoot(await change());
            return true;
        } catch (err) {
            setActionError(getErrorMessage(err, failed));
            setReloadKey(key => key + 1);
            return false;
        } finally {
            setBusy(false);
        }
    }

    return { loot, error: actionError || loadError, busy, act };
}
