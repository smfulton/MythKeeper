import { Navigate, Outlet } from "react-router-dom";
import { useAuth } from "../contexts/AuthContext";
import LoadingScreen from "./ui/LoadingScreen";


export default function ProtectedRoute() {

    const {
        user,
        token,
        loading
    } = useAuth();


if (loading) {

    return (
        <LoadingScreen />
    );

}


    if (!user || !token) {

        return (
            <Navigate
                to="/login"
                replace
            />
        );

    }


    return <Outlet />;

}