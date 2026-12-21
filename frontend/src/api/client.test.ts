import axios, { AxiosError, type AxiosAdapter, type InternalAxiosRequestConfig } from "axios";
import { afterEach, beforeAll, beforeEach, describe, expect, it } from "vitest";

/** A JWT-shaped token that expires `seconds` from now (only the payload matters here). */
function tokenExpiringIn(seconds: number, name = "t"): string {
    const payload = btoa(JSON.stringify({ sub: name, exp: Math.floor(Date.now() / 1000) + seconds }))
        .replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
    return `header.${payload}.sig`;
}

// The client reads localStorage and window; the tests run in Node, so give it small stand-ins.
const store = new Map<string, string>();
Object.assign(globalThis, {
    localStorage: {
        getItem: (key: string) => store.get(key) ?? null,
        setItem: (key: string, value: string) => void store.set(key, value),
        removeItem: (key: string) => void store.delete(key)
    },
    window: { location: { pathname: "/campaigns", href: "/campaigns" } }
});

/** Every request the client makes goes here instead of the network. */
let handle: (config: InternalAxiosRequestConfig) => Promise<{ status: number; data?: unknown }>;
const calls: InternalAxiosRequestConfig[] = [];

const fakeAdapter: AxiosAdapter = async config => {
    calls.push(config);
    const { status, data } = await handle(config);
    const response = { status, data, headers: {}, config, statusText: String(status) };
    if (status >= 400) {
        throw new AxiosError("failed", String(status), config, null, response);
    }
    return response;
};

let client: typeof import("./client");

beforeAll(async () => {
    // Set before the client module creates its axios instances, so both use the fake.
    axios.defaults.adapter = fakeAdapter;
    client = await import("./client");
});

beforeEach(() => {
    store.clear();
    calls.length = 0;
    window.location.href = "/campaigns";
});

afterEach(() => {
    handle = async () => ({ status: 500 });
});

const refreshCalls = () => calls.filter(c => c.url === "/v1/auth/refresh");

describe("tokenExpiry", () => {
    it("reads exp from the payload, in milliseconds", () => {
        const expiry = client.tokenExpiry(tokenExpiringIn(600));
        expect(expiry).not.toBeNull();
        expect(Math.abs(expiry! - (Date.now() + 600_000))).toBeLessThan(2000);
    });

    it("is null for anything that isn't a readable token", () => {
        expect(client.tokenExpiry("nonsense")).toBeNull();
        expect(client.tokenExpiry("a.!!!.c")).toBeNull();
    });
});

describe("refreshing", () => {
    it("keeps a token with time left, without asking the server", async () => {
        const token = tokenExpiringIn(600);
        client.storeToken(token);

        expect(await client.getFreshToken()).toBe(token);
        expect(calls).toHaveLength(0);
    });

    it("renews a token that is about to expire, and sends the cookie to do it", async () => {
        client.storeToken(tokenExpiringIn(20));
        const renewed = tokenExpiringIn(900, "renewed");
        handle = async () => ({ status: 200, data: { token: renewed } });

        expect(await client.getFreshToken()).toBe(renewed);
        expect(localStorage.getItem(client.TOKEN_STORAGE_KEY)).toBe(renewed);
        expect(refreshCalls()[0].withCredentials).toBe(true);
    });

    it("shares one refresh between calls made at the same time", async () => {
        const renewed = tokenExpiringIn(900, "renewed");
        handle = async () => ({ status: 200, data: { token: renewed } });

        const results = await Promise.all([
            client.refreshAccessToken(),
            client.refreshAccessToken(),
            client.getFreshToken()
        ]);

        expect(results).toEqual([renewed, renewed, renewed]);
        expect(refreshCalls()).toHaveLength(1);
    });

    it("drops the token when the server says the sign-in is over", async () => {
        client.storeToken(tokenExpiringIn(5));
        handle = async () => ({ status: 401 });

        expect(await client.refreshAccessToken()).toBeNull();
        expect(localStorage.getItem(client.TOKEN_STORAGE_KEY)).toBeNull();
    });

    it("keeps the token through a network failure, to try again later", async () => {
        const token = tokenExpiringIn(5);
        client.storeToken(token);
        handle = async () => ({ status: 503 });

        expect(await client.refreshAccessToken()).toBeNull();
        expect(localStorage.getItem(client.TOKEN_STORAGE_KEY)).toBe(token);
    });
});

describe("api requests", () => {
    it("renew an expiring token before sending", async () => {
        client.storeToken(tokenExpiringIn(10));
        const renewed = tokenExpiringIn(900, "renewed");
        handle = async config => config.url === "/v1/auth/refresh"
            ? { status: 200, data: { token: renewed } }
            : { status: 200, data: "ok" };

        await client.api.get("/v1/campaigns");

        const sent = calls.find(c => c.url === "/v1/campaigns")!;
        expect(sent.headers.Authorization).toBe(`Bearer ${renewed}`);
        expect(sent.withCredentials).toBeFalsy();
    });

    it("refresh once and retry after a 401", async () => {
        client.storeToken(tokenExpiringIn(600, "refused"));
        const renewed = tokenExpiringIn(900, "renewed");
        handle = async config => {
            if (config.url === "/v1/auth/refresh") {
                return { status: 200, data: { token: renewed } };
            }
            return config.headers.Authorization === `Bearer ${renewed}`
                ? { status: 200, data: "ok" }
                : { status: 401 };
        };

        const response = await client.api.get("/v1/campaigns");

        expect(response.data).toBe("ok");
        expect(refreshCalls()).toHaveLength(1);
        expect(window.location.href).toBe("/campaigns");
    });

    it("send the user to sign in when the refresh is refused too", async () => {
        client.storeToken(tokenExpiringIn(600));
        handle = async () => ({ status: 401 });

        await expect(client.api.get("/v1/campaigns")).rejects.toThrow();

        expect(refreshCalls()).toHaveLength(1);
        expect(window.location.href).toBe("/login");
        expect(localStorage.getItem(client.TOKEN_STORAGE_KEY)).toBeNull();
    });

    it("stay signed in when the server can't be reached for the refresh", async () => {
        const token = tokenExpiringIn(600);
        client.storeToken(token);
        handle = async config => ({ status: config.url === "/v1/auth/refresh" ? 503 : 401 });

        await expect(client.api.get("/v1/campaigns")).rejects.toThrow();

        expect(window.location.href).toBe("/campaigns");
        expect(localStorage.getItem(client.TOKEN_STORAGE_KEY)).toBe(token);
    });

    it("never refresh for a failed sign-in", async () => {
        handle = async () => ({ status: 401 });

        await expect(client.api.post("/v1/auth/login", {})).rejects.toThrow();

        expect(refreshCalls()).toHaveLength(0);
        expect(calls[0].withCredentials).toBe(true);
        expect(window.location.href).toBe("/campaigns");
    });
});

describe("an error for a file download", () => {
    it("still says what the server said", async () => {
        store.set("token", tokenExpiringIn(600));
        handle = async () => ({
            status: 429,
            data: new Blob([JSON.stringify({ message: "Try again in 3 minutes." })], { type: "application/json" })
        });
        const error = await client.api.get("/v1/users/me/export", { responseType: "blob" }).catch(caught => caught);
        expect(client.getErrorMessage(error, "fallback")).toBe("Try again in 3 minutes.");
    });
});

describe("picking a stored sign-in up again", () => {
    const restore = async () => (await import("../contexts/restoreSession")).restoreSession();
    const user = { username: "ana", displayName: "Ana", timeZone: null };

    it("gives the user", async () => {
        const token = tokenExpiringIn(600);
        client.storeToken(token);
        handle = async () => ({ status: 200, data: user });
        expect(await restore()).toEqual({ token, user });
    });

    it("waits for a server that doesn't answer, whether or not the token has run out", async () => {
        for (const seconds of [600, -600]) {
            for (const status of [502, 503, 500, 429]) {
                client.storeToken(tokenExpiringIn(seconds));
                handle = async () => ({ status });
                expect(await restore()).toBe("unreachable");
            }
            client.storeToken(tokenExpiringIn(seconds));
            handle = async () => { throw new AxiosError("Network Error", "ERR_NETWORK"); };
            expect(await restore()).toBe("unreachable");
            expect(localStorage.getItem(client.TOKEN_STORAGE_KEY)).not.toBeNull();
        }
    });

    it("is over when the server says so, or the user is gone", async () => {
        client.storeToken(tokenExpiringIn(-600));
        handle = async () => ({ status: 401 });
        expect(await restore()).toBe("signedOut");

        client.storeToken(tokenExpiringIn(600));
        handle = async () => ({ status: 404 });
        expect(await restore()).toBe("signedOut");
    });
});
