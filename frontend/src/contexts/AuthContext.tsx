import {
    createContext,
    useContext,
    useEffect,
    useState
} from "react";

import {
    login as loginRequest
} from "../features/auth/services/authService";

import {
    getCurrentUser
} from "../features/users/services/userService";

interface User {

    id: number;

    username: string;

    displayName: string;

}

interface AuthContextType {

    user: User | null;

    token: string | null;

    login: (
        username: string,
        password: string
    ) => Promise<void>;

    logout: () => void;

    loading: boolean;

}

const AuthContext =
    createContext<AuthContextType | undefined>(
        undefined
    );


export function AuthProvider(
    { children }: { children: React.ReactNode }
) {


    const [user, setUser] =
        useState<User | null>(null);



    const [token, setToken] =
        useState<string | null>(
            localStorage.getItem("token")
        );



    const [loading, setLoading] =
        useState(true);

    useEffect(() => {

        async function loadUser() {


            if (!token) {

                setLoading(false);

                return;

            }

            try {


                const currentUser =
                    await getCurrentUser();


                setUser(currentUser);


            } catch (error) {


                console.error(
                    "Failed to restore session",
                    error
                );


                logout();


            } finally {


                setLoading(false);

            }

        }

        loadUser();

    }, [token]);

    async function login(
        username: string,
        password: string
    ) {


        const response =
            await loginRequest({
                username,
                password
            });



        localStorage.setItem(
            "token",
            response.token
        );



        setToken(
            response.token
        );



        const currentUser =
            await getCurrentUser();



        setUser(
            currentUser
        );

    }

    function logout() {


        localStorage.removeItem(
            "token"
        );


        setToken(null);

        setUser(null);

    }

    return (

        <AuthContext.Provider

            value={{

                user,

                token,

                login,

                logout,

                loading

            }}

        >

            {children}

        </AuthContext.Provider>

    );

}

export function useAuth() {


    const context =
        useContext(AuthContext);

    if (!context) {

        throw new Error(
            "useAuth must be used inside AuthProvider"
        );

    }

    return context;

}