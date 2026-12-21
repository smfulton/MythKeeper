import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";

import { getErrorMessage } from "../../../api/client";
import Input from "../../../components/ui/Input";
import { useAuth } from "../../../contexts/AuthContext";
import { resetPassword } from "../services/authService";
import { newPasswordProblem, tokenFromHash } from "../utils/resetLink";

/** Opened from the emailed link: sets a new password, then asks to sign in with it. */
export default function ResetPassword() {
    const navigate = useNavigate();
    const { user, logout } = useAuth();
    // Read once and taken out of the address bar, so it isn't left in the history.
    const [token] = useState(() => {
        const found = tokenFromHash(window.location.hash);
        if (window.location.hash) {
            window.history.replaceState(null, "", window.location.pathname);
        }
        return found;
    });
    const [password, setPassword] = useState("");
    const [again, setAgain] = useState("");
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");

    if (!token) {
        return (
            <div className="space-y-4 text-center text-sm">
                <p className="text-zinc-700 dark:text-zinc-300">This link is incomplete. Open it again from the email, or ask for a new one.</p>
                <Link to="/forgot-password" className="font-medium text-indigo-600 hover:text-indigo-500 dark:text-indigo-400">Ask for a new link</Link>
            </div>
        );
    }

    async function handleSubmit(event: React.FormEvent) {
        event.preventDefault();
        const problem = newPasswordProblem(password, again);
        if (problem) {
            setError(problem);
            return;
        }
        setBusy(true);
        setError("");
        try {
            await resetPassword(token!, password);
            // Every sign-in ended, this one too.
            if (user) {
                logout();
            }
            navigate("/login", { replace: true, state: { notice: "Your password is changed. Sign in with the new one." } });
        } catch (err) {
            setError(getErrorMessage(err, "Could not set the password."));
            setBusy(false);
        }
    }

    return (
        <form onSubmit={handleSubmit} className="space-y-5">
            <p className="text-sm text-zinc-600 dark:text-zinc-400">
                Choose a new password. Every device signed in to your account will be signed out.
            </p>
            <Input type="password" placeholder="New password" aria-label="New password" autoComplete="new-password" required
                value={password} onChange={e => setPassword(e.target.value)} />
            <Input type="password" placeholder="New password again" aria-label="New password again" autoComplete="new-password" required
                value={again} onChange={e => setAgain(e.target.value)} />
            <button type="submit" disabled={busy}
                className="w-full rounded-lg bg-indigo-600 py-3 font-medium text-white transition-colors hover:bg-indigo-500 disabled:opacity-50">
                {busy ? "Saving…" : "Set the new password"}
            </button>
            {error && (
                <p className="text-center text-sm text-red-500">
                    {error}{" "}
                    {error.includes("no longer works") && <Link to="/forgot-password" className="font-medium text-indigo-600 dark:text-indigo-400">Ask for a new link</Link>}
                </p>
            )}
        </form>
    );
}
