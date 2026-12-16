import { useEffect, useState } from "react";

/** Reads a per-user setting saved in the browser. */
export function stored<T extends string>(key: string, fallback: T, allowed?: readonly T[]): T {
    const value = localStorage.getItem(key) as T | null;
    return value != null && (!allowed || allowed.includes(value)) ? value : fallback;
}

/** A true/false setting remembered in the browser under the given key. */
export function useStoredFlag(key: string, fallback: boolean): [boolean, (value: boolean | ((current: boolean) => boolean)) => void] {
    const [value, setValue] = useState(() => stored(key, String(fallback)) === "true");
    useEffect(() => {
        localStorage.setItem(key, String(value));
    }, [key, value]);
    return [value, setValue];
}
