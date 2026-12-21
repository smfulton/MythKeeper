import { useState } from "react";
import { useAuth } from "../../../contexts/AuthContext";
import { useLocation, useNavigate } from "react-router-dom";
import { Link } from "react-router-dom";
import Input from "../../../components/ui/Input";
import axios from "axios";


export default function Login() {

    const { login } = useAuth();

    const navigate = useNavigate();
    const { state } = useLocation();
    const notice = (state as { notice?: string } | null)?.notice;


    const [username, setUsername] =
        useState("");

    const [password, setPassword] =
        useState("");

    const [error, setError] =
        useState("");



    async function handleSubmit(
        event: React.FormEvent
    ) {

        event.preventDefault();

        setError("");

        try {

            await login(
                username,
                password
            );


            console.log(
                "Logged in"
            );


            navigate((state as { from?: string } | null)?.from ?? "/dashboard");


        } catch (error) {

            if (axios.isAxiosError(error)) {

                setError(
                    error.response?.data?.message ??
                    "Invalid username or password"
                );

            } else {

                setError(
                    "Something went wrong"
                );

            }

        }
    }



    return (

        <form
            onSubmit={handleSubmit}
            className="
                space-y-5
            "
        >

            {notice && !error && (
                <p role="status" className="rounded-lg bg-emerald-50 p-3 text-center text-sm text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300">
                    {notice}
                </p>
            )}

            <Input
                placeholder="Username"
                value={username}
                onChange={
                    e => setUsername(e.target.value)
                }
            />

            <Input
                placeholder="Password"
                type="password"
                value={password}
                onChange={
                    e => setPassword(e.target.value)
                }
            />


            <div className="-mt-2 text-right text-sm">
                <Link to="/forgot-password" className="text-indigo-600 hover:text-indigo-500 dark:text-indigo-400">
                    Forgot your password?
                </Link>
            </div>

            <button
                type="submit"
                className="
                    w-full

                    rounded-lg

                    bg-indigo-600

                    py-3

                    font-medium

                    text-white

                    transition-colors

                    hover:bg-indigo-500
                "
            >
                Login
            </button>


            {error && (
                <p
                    className="
                        text-center
                        text-sm
                        text-red-500
                    "
                >
                    {error}
                </p>
            )}

            <div
                className="
                    text-center
                    text-sm
                "
            >
                <span
                    className="
                        text-zinc-600
                        dark:text-zinc-400
                    "
                >
                    Don't have an account?
                </span>

                <Link
                    to="/register"
                    className="
                        ml-1

                        font-medium

                        text-indigo-600

                        hover:text-indigo-500

                        dark:text-indigo-400

                        dark:hover:text-indigo-300
                    "
                >
                    Register
                </Link>
            </div>

        </form>

    );
}