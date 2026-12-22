import axios, { type InternalAxiosRequestConfig } from "axios";

/** A phone on the dev server's network link: "localhost" would be the phone, so calls go through that server. */
const throughDevServer = import.meta.env.DEV && typeof window !== "undefined" && !["localhost", "127.0.0.1"].includes(window.location.hostname);

export const API_BASE_URL =
    import.meta.env.VITE_API_URL ?? (throughDevServer ? `${window.location.origin}/api` : "http://localhost:8080/api");

/** The short-lived access token. The refresh token is an httpOnly cookie that scripts never see. */
export const TOKEN_STORAGE_KEY = "token";

/** The live-session WebSocket: same server as the API, at /ws (e.g. ws://localhost:8080/ws). */
export const WS_URL =
    import.meta.env.VITE_WS_URL ??
    API_BASE_URL.replace(/^http/, "ws").replace(/\/api\/?$/, "") + "/ws";

/** Renew this long before the access token runs out, so no request goes out with a stale one. */
const REFRESH_MARGIN_MS = 60_000;

/** Calls that carry the refresh cookie and must never trigger a refresh themselves. */
const AUTH_PATHS = ["/v1/auth/login", "/v1/auth/register", "/v1/auth/refresh", "/v1/auth/logout"];

export const api = axios.create({
    baseURL: API_BASE_URL,
    headers: {
        "Content-Type": "application/json",
    },
});

/**
 * For the refresh call only: no interceptors, so it can't loop. withCredentials sends the
 * refresh cookie cross-origin (the server's CORS allows credentials for its listed origins).
 */
const authApi = axios.create({ baseURL: API_BASE_URL, withCredentials: true });

export function storeToken(token: string | null): void {
    if (token) {
        localStorage.setItem(TOKEN_STORAGE_KEY, token);
    } else {
        localStorage.removeItem(TOKEN_STORAGE_KEY);
    }
}

/** When the token expires (ms since epoch), from its own claims; null if it can't be read. */
export function tokenExpiry(token: string): number | null {
    try {
        const payload = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
        const exp = (JSON.parse(atob(payload)) as { exp?: unknown }).exp;
        return typeof exp === "number" ? exp * 1000 : null;
    } catch {
        return null;
    }
}

function expiresSoon(token: string): boolean {
    const expiry = tokenExpiry(token);
    return expiry !== null && expiry - Date.now() < REFRESH_MARGIN_MS;
}

let refreshing: Promise<string | null> | null = null;

/**
 * Swaps the refresh cookie for a new access token and stores it. Calls made while one is in
 * flight share it, so a burst of requests causes one refresh. Resolves to null when the sign-in
 * is over (expired, revoked or never there).
 */
export function refreshAccessToken(): Promise<string | null> {
    refreshing ??= authApi
        .post<{ token: string }>("/v1/auth/refresh")
        .then(response => {
            storeToken(response.data.token);
            return response.data.token;
        })
        .catch(error => {
            // Only a definite "no" ends the sign-in; a network blip leaves the token for a retry.
            if (axios.isAxiosError(error) && error.response?.status === 401) {
                storeToken(null);
            }
            return null;
        })
        .finally(() => {
            refreshing = null;
        });
    return refreshing;
}

/** A token that is good for at least another minute (refreshed if needed), or null. */
export async function getFreshToken(): Promise<string | null> {
    const token = localStorage.getItem(TOKEN_STORAGE_KEY);
    if (token && !expiresSoon(token)) {
        return token;
    }
    // No token at all: the refresh cookie may still hold a live sign-in.
    return refreshAccessToken();
}

function isAuthCall(url: string | undefined): boolean {
    return AUTH_PATHS.some(path => url?.includes(path));
}

function goToLogin(): void {
    storeToken(null);
    if (window.location.pathname !== "/login") {
        window.location.href = "/login";
    }
}

api.interceptors.request.use(async config => {
    if (isAuthCall(config.url)) {
        // Sign-in, sign-out and password calls carry the refresh cookie.
        config.withCredentials = true;
        return config;
    }

    let token = localStorage.getItem(TOKEN_STORAGE_KEY);
    if (token && expiresSoon(token)) {
        token = await refreshAccessToken();
    }
    if (token) {
        config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
});

type RetriableConfig = InternalAxiosRequestConfig & { _retried?: boolean };

api.interceptors.response.use(
    response => response,
    async error => {
        const config = error.config as RetriableConfig | undefined;

        // A file was asked for, so the error came as one too: read it, or its message would be lost.
        if (error.response?.data instanceof Blob && error.response.data.type.includes("json")) {
            error.response.data = await error.response.data.text().then(JSON.parse).catch(() => null);
        }

        if (error.response?.status !== 401 || !config || isAuthCall(config.url)) {
            return Promise.reject(error);
        }

        // The access token was refused (expired early, or the clock is off): refresh once and retry.
        if (!config._retried) {
            config._retried = true;
            const token = await refreshAccessToken();
            if (token) {
                config.headers.Authorization = `Bearer ${token}`;
                return api(config);
            }
            // Refused is one thing (the token is gone then); not reached is another: the server may be
            // restarting, and the sign-in is still good.
            if (localStorage.getItem(TOKEN_STORAGE_KEY)) {
                return Promise.reject(error);
            }
        }

        // The sign-in itself is over.
        goToLogin();
        return Promise.reject(error);
    }
);

/** Pulls the `message` from an ApiError body, or falls back to the given text. */
export function getErrorMessage(error: unknown, fallback: string): string {
    if (axios.isAxiosError(error)) {
        const message = error.response?.data?.message;
        if (typeof message === "string" && message.length > 0) {
            return message;
        }
    }
    return fallback;
}
