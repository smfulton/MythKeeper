import { Navigate, Outlet, useLocation } from "react-router-dom";
import { useAuth } from "../contexts/AuthContext";
import Restoring from "./Restoring";

/** Wraps login/register: signed-in users are sent to the page they came for, or the dashboard. */
export default function PublicRoute() {
    const { user, loading } = useAuth();
    const { state } = useLocation();

    if (loading) {
        return <Restoring />;
    }

    if (user) {
        return <Navigate to={(state as { from?: string } | null)?.from ?? "/dashboard"} replace />;
    }

    return <Outlet />;
}
