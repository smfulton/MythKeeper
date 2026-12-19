import { useEffect, useState } from "react";

import type { RollMode } from "../types/live";

/** Reads a per-user setting saved in the browser. */
export function stored<T extends string>(key: string, fallback: T, allowed?: readonly T[]): T {
    const value = localStorage.getItem(key) as T | null;
    return value != null && (!allowed || allowed.includes(value)) ? value : fallback;
}

/** Who rolls go to, remembered for the dice tray and the sheets together. */
export function useRollMode(): [RollMode, (mode: RollMode) => void] {
    const [mode, setMode] = useState(() => stored<RollMode>("mk.live.rollMode", "everyone", ["everyone", "gm", "self"]));
    useEffect(() => {
        localStorage.setItem("mk.live.rollMode", mode);
    }, [mode]);
    return [mode, setMode];
}

/** Whether to show the advantage buttons: a switch in the chat's help. */
export const SHOW_ADVANTAGE_KEY = "mk.live.showAdvantage";

/** A true/false setting remembered in the browser under the given key. */
export function useStoredFlag(key: string, fallback: boolean): [boolean, (value: boolean | ((current: boolean) => boolean)) => void] {
    const [value, setValue] = useState(() => stored(key, String(fallback)) === "true");
    useEffect(() => {
        localStorage.setItem(key, String(value));
    }, [key, value]);
    return [value, setValue];
}
