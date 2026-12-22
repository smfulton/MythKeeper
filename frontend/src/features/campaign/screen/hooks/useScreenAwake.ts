import { useEffect, useState } from "react";

/** Keeps the TV from going dark, where the browser can. The browser lets go whenever the page is hidden. */
export function useScreenAwake(): void {
    useEffect(() => {
        let lock: WakeLockSentinel | null = null;
        let stopped = false;
        const hold = async () => {
            if (document.visibilityState === "visible" && "wakeLock" in navigator) {
                try {
                    lock = await navigator.wakeLock.request("screen");
                    if (stopped) {
                        void lock.release();
                    }
                } catch {
                    // Not allowed, e.g. on a low battery: the screen follows its own settings.
                }
            }
        };
        void hold();
        document.addEventListener("visibilitychange", hold);
        return () => {
            stopped = true;
            document.removeEventListener("visibilitychange", hold);
            void lock?.release();
        };
    }, []);
}

const IDLE_MS = 3_000;

/** True for a moment after the mouse or a finger moved: time for the pointer and the buttons. */
export function useRecentlyMoved(): boolean {
    const [moved, setMoved] = useState(false);
    useEffect(() => {
        let timer: number | undefined;
        const onMove = () => {
            setMoved(true);
            window.clearTimeout(timer);
            timer = window.setTimeout(() => setMoved(false), IDLE_MS);
        };
        window.addEventListener("pointermove", onMove);
        window.addEventListener("pointerdown", onMove);
        return () => {
            window.clearTimeout(timer);
            window.removeEventListener("pointermove", onMove);
            window.removeEventListener("pointerdown", onMove);
        };
    }, []);
    return moved;
}
