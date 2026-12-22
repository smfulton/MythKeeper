import { useEffect, useRef, useState } from "react";

import type { RollMode } from "../types/live";

/** Reads a per-user setting saved in the browser. */
export function stored<T extends string>(key: string, fallback: T, allowed?: readonly T[]): T {
    const value = localStorage.getItem(key) as T | null;
    return value != null && (!allowed || allowed.includes(value)) ? value : fallback;
}

const watchers = new Set<(key: string) => void>();

/** Remembers a setting, and keeps every part of the page that uses it the same: the chat and the sheet beside the map. */
function useRemembered(key: string, value: string, follow: (stored: string) => void) {
    useEffect(() => {
        if (localStorage.getItem(key) !== value) {
            localStorage.setItem(key, value);
            watchers.forEach(watcher => watcher(key));
        }
    }, [key, value]);

    const latest = useRef(follow);
    useEffect(() => {
        latest.current = follow;
    });
    useEffect(() => {
        const watcher = (changed: string) => {
            if (changed === key) {
                latest.current(localStorage.getItem(key) ?? "");
            }
        };
        watchers.add(watcher);
        return () => {
            watchers.delete(watcher);
        };
    }, [key]);
}

/** Who rolls go to, remembered for the dice tray and the sheets together. */
export function useRollMode(): [RollMode, (mode: RollMode) => void] {
    const [mode, setMode] = useState(() => stored<RollMode>("mk.live.rollMode", "everyone", ["everyone", "gm", "self"]));
    useRemembered("mk.live.rollMode", mode, value => setMode(value as RollMode));
    return [mode, setMode];
}

/** Whether to show the advantage buttons: a switch in the chat's help. */
export const SHOW_ADVANTAGE_KEY = "mk.live.showAdvantage";

/** A true/false setting remembered in the browser under the given key. */
export function useStoredFlag(key: string, fallback: boolean): [boolean, (value: boolean | ((current: boolean) => boolean)) => void] {
    const [value, setValue] = useState(() => stored(key, String(fallback)) === "true");
    useRemembered(key, String(value), text => setValue(text === "true"));
    return [value, setValue];
}
