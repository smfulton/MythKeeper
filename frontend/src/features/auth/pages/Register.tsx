import { useState } from "react";
import { api } from "../../../api/client";
import { Link, useLocation, useNavigate } from "react-router-dom";
import Input from "../../../components/ui/Input";
import Button from "../../../components/ui/Button";
import axios from "axios";
import { useAuth } from "../../../contexts/AuthContext";


export default function Register() {

    const navigate = useNavigate();
    const { login } = useAuth();
    const { state } = useLocation();
    const { from, notice } = (state as { from?: string; notice?: string } | null) ?? {};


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


            // Signed in at once, and on to the page they came for (an invite, say).
            try {
                await login(username, password);
                navigate(from ?? "/dashboard");
            } catch {
                navigate("/login", { state: { from, notice: "Your account is ready. Sign in to go on." } });
            }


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

            {notice && !error && (
                <p role="status" className="rounded-lg bg-emerald-50 p-3 text-center text-sm text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300">
                    {notice}
                </p>
            )}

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



            <div className="text-center text-sm">
                <span className="text-zinc-600 dark:text-zinc-400">Already have an account?</span>
                <Link to="/login" state={state} className="ml-1 font-medium text-indigo-600 hover:text-indigo-500 dark:text-indigo-400">
                    Login
                </Link>
            </div>


        </form>

    );

}