import { Navigate } from "react-router-dom";
import { useAuth } from "../contexts/AuthContext";


interface PublicRouteProps {
    children: React.ReactNode;
}


export default function PublicRoute(
    { children }: PublicRouteProps
) {

    const {
        user,
        loading
    } = useAuth();


    if (loading) {
        return <p>Loading...</p>;
    }


    if (user) {
        return <Navigate to="/dashboard" />;
    }


    return children;
}