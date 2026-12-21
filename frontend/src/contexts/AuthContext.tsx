import {
    createContext,
    useCallback,
    useContext,
    useEffect,
    useMemo,
    useState
} from "react";

import { storeToken, TOKEN_STORAGE_KEY } from "../api/client";
import { login as loginRequest, logout as logoutRequest } from "../features/auth/services/authService";
import type { UserResponse } from "../features/users/services/userService";
import { restoreSession, retryDelay } from "./restoreSession";

interface AuthContextType {
    user: UserResponse | null;
    token: string | null;
    login: (username: string, password: string) => Promise<void>;
    logout: () => void;
    /** Replace the signed-in user after a profile change, so the header updates at once. */
    updateUser: (user: UserResponse) => void;
    loading: boolean;
    /** Still loading because the server doesn't answer; it is tried again and again. */
    unreachable: boolean;
}

const AuthContext = createContext<AuthContextType | undefined>(undefined);

export function AuthProvider({ children }: { children: React.ReactNode }) {

    const [user, setUser] = useState<UserResponse | null>(null);

    const [token, setToken] = useState<string | null>(
        () => localStorage.getItem(TOKEN_STORAGE_KEY)
    );

    // Only "loading" when there is a stored token to restore on first render. (Signing out clears
    // it, so without one there is no sign-in for the refresh cookie to restore either.)
    const [loading, setLoading] = useState<boolean>(() => token !== null);

    const [unreachable, setUnreachable] = useState(false);

    /** Forget the sign-in in this tab only (the server side is handled by logout). */
    const clearSession = useCallback(() => {
        storeToken(null);
        setToken(null);
        setUser(null);
        setLoading(false);
        setUnreachable(false);
    }, []);

    const logout = useCallback(() => {
        // Revoke the refresh token so this device can't silently sign back in. Best effort:
        // the tab signs out either way.
        logoutRequest().catch(error => console.warn("Sign-out request failed", error));
        clearSession();
    }, [clearSession]);

    // Restore the session on page load. An expired stored token is renewed from the refresh cookie.
    // While the server doesn't answer (it restarts with every update), keep trying: signing out
    // would lose the page and make everyone sign in again.
    useEffect(() => {
        if (!loading) {
            return;
        }

        let cancelled = false;
        let failures = 0;
        let timer: number | undefined;

        const attempt = async () => {
            const restored = await restoreSession();
            if (cancelled) {
                return;
            }
            if (restored === "unreachable") {
                failures++;
                setUnreachable(true);
                timer = window.setTimeout(() => void attempt(), retryDelay(failures));
                return;
            }
            if (restored === "signedOut") {
                clearSession();
                return;
            }
            setToken(restored.token);
            setUser(restored.user);
            setUnreachable(false);
            setLoading(false);
        };
        void attempt();

        return () => {
            cancelled = true;
            window.clearTimeout(timer);
        };
    }, [loading, clearSession]);

    // Signed out in another tab: follow it here. (Token renewals from other tabs need nothing:
    // every request reads the stored token fresh.)
    useEffect(() => {
        const onStorage = (event: StorageEvent) => {
            if (event.key === TOKEN_STORAGE_KEY && event.newValue === null) {
                clearSession();
            }
        };
        window.addEventListener("storage", onStorage);
        return () => window.removeEventListener("storage", onStorage);
    }, [clearSession]);

    const login = useCallback(async (username: string, password: string) => {
        const response = await loginRequest({ username, password });

        storeToken(response.token);

        // The login response already carries the user, so no extra /me call.
        setUser(response.user);
        setToken(response.token);
        setLoading(false);
    }, []);

    const updateUser = useCallback((updated: UserResponse) => setUser(updated), []);

    const value = useMemo(
        () => ({ user, token, login, logout, updateUser, loading, unreachable }),
        [user, token, login, logout, updateUser, loading, unreachable]
    );

    return (
        <AuthContext.Provider value={value}>
            {children}
        </AuthContext.Provider>
    );
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth() {
    const context = useContext(AuthContext);

    if (!context) {
        throw new Error("useAuth must be used inside AuthProvider");
    }

    return context;
}
