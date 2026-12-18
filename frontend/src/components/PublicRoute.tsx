import { Navigate, Outlet, useLocation } from "react-router-dom";
import { useAuth } from "../contexts/AuthContext";
import LoadingScreen from "./ui/LoadingScreen";

/** Wraps login/register: signed-in users are sent to the page they came for, or the dashboard. */
export default function PublicRoute() {
    const { user, loading } = useAuth();
    const { state } = useLocation();

    if (loading) {
        return <LoadingScreen />;
    }

    if (user) {
        return <Navigate to={(state as { from?: string } | null)?.from ?? "/dashboard"} replace />;
    }

    return <Outlet />;
}
