import { Navigate, Outlet, useLocation } from "react-router-dom";
import { useAuth } from "../contexts/AuthContext";
import LoadingScreen from "./ui/LoadingScreen";


export default function ProtectedRoute() {

    const {
        user,
        token,
        loading
    } = useAuth();

    const { pathname, search } = useLocation();


if (loading) {

    return (
        <LoadingScreen />
    );

}


    if (!user || !token) {

        return (
            <Navigate
                to="/login"
                // So a shared campaign link still opens after signing in.
                state={{ from: pathname + search }}
                replace
            />
        );

    }


    return <Outlet />;

}