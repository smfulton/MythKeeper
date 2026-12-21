import axios from "axios";

import { API_BASE_URL } from "../api/client";

/** What the server is told about an error in the app: nothing about who, and no ids. */
export interface ErrorReport {
    type: string;
    message: string;
    stack: string;
    page: string;
}

/** An error that keeps coming (in a timer, say) is one error. */
const MAX_REPORTS = 5;

/** The page's address without the ids and the name of the campaign in it. */
export function pageName(path: string): string {
    const [, first, ...rest] = path.split("/");
    if (first === "c") {
        // /c/:campaign/:name/:section/:item/...
        const [, , section, item, ...more] = rest;
        return ["", "c", "…", section, item && "…", ...more].filter(part => part !== undefined).join("/");
    }
    return path;
}

/** Not ours, or already known to the server. */
export function isWorthReporting(error: unknown): error is Error {
    if (!(error instanceof Error) || axios.isAxiosError(error) || axios.isCancel(error) || error.name === "AbortError") {
        return false;
    }
    return !/-extension:\/\//.test(error.stack ?? "") && !error.message.startsWith("ResizeObserver loop");
}

const reported = new Map<string, Promise<string | null>>();

/** Tells the server, once for each error. Resolves to the code it gave it, or null. Never rejects. */
export function reportError(error: unknown): Promise<string | null> {
    if (!isWorthReporting(error)) {
        return Promise.resolve(null);
    }
    const key = `${error.name}|${error.message}|${error.stack?.slice(0, 500)}`;
    const known = reported.get(key);
    if (known) {
        return known;
    }
    if (reported.size >= MAX_REPORTS) {
        return Promise.resolve(null);
    }
    const report: ErrorReport = {
        type: error.name.slice(0, 100),
        message: error.message.slice(0, 1000),
        stack: (error.stack ?? "").slice(0, 10_000),
        page: pageName(window.location.pathname).slice(0, 200)
    };
    // Plain axios: without the sign-in, so the server can't know who it was.
    const code = axios.post<{ code: string }>(`${API_BASE_URL}/v1/client-errors`, report, { timeout: 10_000 })
        .then(response => response.data.code)
        .catch(() => null);
    reported.set(key, code);
    return code;
}

/** Errors outside of rendering: in event handlers, timers and promises. */
export function watchForErrors(): void {
    window.addEventListener("error", event => void reportError(event.error));
    window.addEventListener("unhandledrejection", event => void reportError(event.reason));
}
