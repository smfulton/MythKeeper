import { useAuth } from "../contexts/AuthContext";
import LoadingScreen from "./ui/LoadingScreen";

/** While the stored sign-in is picked up again; says so when the server doesn't answer. */
export default function Restoring() {
    const { unreachable, logout } = useAuth();

    if (!unreachable) {
        return <LoadingScreen />;
    }
    return (
        <LoadingScreen text="Can't reach the server. Trying again...">
            <p className="max-w-sm text-center text-sm text-zinc-500">
                It may be restarting, or your connection is down. You stay signed in, and this page opens by itself.
            </p>
            <button type="button" onClick={logout} className="text-sm text-zinc-500 underline hover:text-zinc-900 dark:hover:text-zinc-100">
                Sign out instead
            </button>
        </LoadingScreen>
    );
}
