import axios from "axios";

import { getFreshToken, TOKEN_STORAGE_KEY } from "../api/client";
import { getCurrentUser, type UserResponse } from "../features/users/services/userService";

/** "unreachable": no answer either way, as while the server restarts. Worth trying again. */
export type Restored = { token: string; user: UserResponse } | "signedOut" | "unreachable";

/** Answers that say nothing about the sign-in: too many requests, and trouble on the server or in front of it. */
function isPassing(status: number | undefined): boolean {
    return status === undefined || status === 401 || status === 408 || status === 429 || status >= 500;
}

/** Picks the stored sign-in up again when the page loads. */
export async function restoreSession(): Promise<Restored> {
    // A definite no takes the stored token away (see client.ts); a 401 that leaves it was no such thing.
    const stillThere = () => localStorage.getItem(TOKEN_STORAGE_KEY) !== null;

    const token = await getFreshToken();
    if (!token) {
        return stillThere() ? "unreachable" : "signedOut";
    }
    try {
        const user = await getCurrentUser();
        return { token, user };
    } catch (error) {
        if (!stillThere()) {
            return "signedOut";
        }
        return axios.isAxiosError(error) && isPassing(error.response?.status) ? "unreachable" : "signedOut";
    }
}

/** Milliseconds before the next try: soon at first, then every 5 seconds. */
export function retryDelay(failures: number): number {
    return Math.min(failures, 5) * 1000;
}
