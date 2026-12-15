import axios from "axios";

const API_BASE_URL =
    import.meta.env.VITE_API_URL ?? "http://localhost:8080/api";

export const TOKEN_STORAGE_KEY = "token";

/** The live-session WebSocket: same server as the API, at /ws (e.g. ws://localhost:8080/ws). */
export const WS_URL =
    import.meta.env.VITE_WS_URL ??
    API_BASE_URL.replace(/^http/, "ws").replace(/\/api\/?$/, "") + "/ws";

export const api = axios.create({
    baseURL: API_BASE_URL,
    headers: {
        "Content-Type": "application/json",
    },
});

api.interceptors.request.use(config => {
    const token = localStorage.getItem(TOKEN_STORAGE_KEY);

    if (token) {
        config.headers.Authorization = `Bearer ${token}`;
    }

    return config;
});

api.interceptors.response.use(
    response => response,
    error => {
        const status = error.response?.status;
        const url: string | undefined = error.config?.url;

        const isAuthRequest =
            url?.includes("/auth/login") || url?.includes("/auth/register");

        // Expired or invalid token: drop it and send the user to log in again.
        if (status === 401 && !isAuthRequest) {
            localStorage.removeItem(TOKEN_STORAGE_KEY);

            if (window.location.pathname !== "/login") {
                window.location.href = "/login";
            }
        }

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
