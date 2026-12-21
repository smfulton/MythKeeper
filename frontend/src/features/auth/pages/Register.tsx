import { useState } from "react";
import { api } from "../../../api/client";
import { Link, useNavigate } from "react-router-dom";
import Input from "../../../components/ui/Input";
import Button from "../../../components/ui/Button";
import axios from "axios";


export default function Register() {

    const navigate = useNavigate();


    const [username, setUsername] =
        useState("");

    const [email, setEmail] =
        useState("");

    const [displayName, setDisplayName] =
        useState("");

    const [password, setPassword] =
        useState("");

    const [error, setError] =
        useState("");


    const [loading, setLoading] =
        useState(false);



    async function handleSubmit(
        event: React.FormEvent
    ) {

        event.preventDefault();

        setError("");
        setLoading(true);


        try {

            await api.post(
                "/v1/auth/register",
                {
                    username,
                    email,
                    displayName,
                    password
                }
            );


            navigate("/login");


        } catch (error) {

            if (axios.isAxiosError(error)) {

                setError(
                    error.response?.data?.message ??
                    "Registration failed"
                );

            } else {

                setError(
                    "Something went wrong"
                );

            }

        } finally {

            setLoading(false);

        }

    }



    return (

        <form
            onSubmit={handleSubmit}
            className="
                space-y-5
            "
        >

            <Input
                placeholder="Display Name"
                value={displayName}
                onChange={
                    e => setDisplayName(e.target.value)
                }
            />


            <Input
                placeholder="Username"
                value={username}
                onChange={
                    e => setUsername(e.target.value)
                }
            />


            <Input
                type="email"
                placeholder="Email"
                value={email}
                onChange={
                    e => setEmail(e.target.value)
                }
            />


            <Input
                type="password"
                placeholder="Password"
                value={password}
                onChange={
                    e => setPassword(e.target.value)
                }
            />


            <p className="text-xs text-zinc-500">
                By creating an account you agree to the{" "}
                <Link to="/legal#terms" className="text-indigo-600 hover:underline dark:text-indigo-400">terms of use</Link>
                {" "}and accept the{" "}
                <Link to="/legal#privacy" className="text-indigo-600 hover:underline dark:text-indigo-400">privacy policy</Link>.
            </p>

            <Button
                type="submit"
                disabled={loading}
                className="
                    w-full

                    rounded-lg

                    bg-indigo-600

                    py-3

                    font-medium

                    text-white

                    transition-colors

                    hover:bg-indigo-500

                    disabled:cursor-not-allowed
                    disabled:opacity-50
                "
            >

                {
                    loading
                        ? "Creating Account..."
                        : "Register"
                }

            </Button>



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



            <button
                type="button"
                onClick={() => navigate("/login")}
                className="
                    w-full

                    text-sm

                    text-zinc-600

                    hover:text-indigo-500

                    dark:text-zinc-400
                "
            >
                Already have an account? Login
            </button>


        </form>

    );

}