import {
    createContext,
    useCallback,
    useContext,
    useEffect,
    useMemo,
    useState
} from "react";

import { TOKEN_STORAGE_KEY } from "../api/client";
import { login as loginRequest } from "../features/auth/services/authService";
import {
    getCurrentUser,
    type UserResponse
} from "../features/users/services/userService";

interface AuthContextType {
    user: UserResponse | null;
    token: string | null;
    login: (username: string, password: string) => Promise<void>;
    logout: () => void;
    /** Replace the signed-in user after a profile change, so the header updates at once. */
    updateUser: (user: UserResponse) => void;
    loading: boolean;
}

const AuthContext = createContext<AuthContextType | undefined>(undefined);

export function AuthProvider({ children }: { children: React.ReactNode }) {

    const [user, setUser] = useState<UserResponse | null>(null);

    const [token, setToken] = useState<string | null>(
        () => localStorage.getItem(TOKEN_STORAGE_KEY)
    );

    // Only "loading" when there is a stored token to restore on first render.
    const [loading, setLoading] = useState<boolean>(() => token !== null);

    const logout = useCallback(() => {
        localStorage.removeItem(TOKEN_STORAGE_KEY);
        setToken(null);
        setUser(null);
        setLoading(false);
    }, []);

    // Restore the session from a stored token on page load.
    useEffect(() => {
        if (!token || user) {
            return;
        }

        let cancelled = false;

        getCurrentUser()
            .then(currentUser => {
                if (!cancelled) {
                    setUser(currentUser);
                }
            })
            .catch(error => {
                console.error("Failed to restore session", error);
                if (!cancelled) {
                    logout();
                }
            })
            .finally(() => {
                if (!cancelled) {
                    setLoading(false);
                }
            });

        return () => {
            cancelled = true;
        };
    }, [token, user, logout]);

    const login = useCallback(async (username: string, password: string) => {
        const response = await loginRequest({ username, password });

        localStorage.setItem(TOKEN_STORAGE_KEY, response.token);

        // The login response already carries the user, so no extra /me call.
        setUser(response.user);
        setToken(response.token);
        setLoading(false);
    }, []);

    const updateUser = useCallback((updated: UserResponse) => setUser(updated), []);

    const value = useMemo(
        () => ({ user, token, login, logout, updateUser, loading }),
        [user, token, login, logout, updateUser, loading]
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
