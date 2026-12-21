import { useState } from "react";
import { Link } from "react-router-dom";

import { getErrorMessage } from "../../../api/client";
import Input from "../../../components/ui/Input";
import { requestPasswordReset } from "../services/authService";

/** Asks for a link to set a new password. Says the same whether or not the address has an account. */
export default function ForgotPassword() {
    const [email, setEmail] = useState("");
    const [sent, setSent] = useState(false);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");

    async function handleSubmit(event: React.FormEvent) {
        event.preventDefault();
        setBusy(true);
        setError("");
        try {
            await requestPasswordReset(email);
            setSent(true);
        } catch (err) {
            setError(getErrorMessage(err, "Something went wrong. Please try again."));
        } finally {
            setBusy(false);
        }
    }

    if (sent) {
        return (
            <div className="space-y-4 text-center text-sm">
                <p className="text-zinc-700 dark:text-zinc-300">
                    If <strong>{email.trim()}</strong> belongs to an account, a link to set a new password is on its way.
                    It works for 30 minutes. Check your spam folder if it doesn't arrive.
                </p>
                <Link to="/login" className="font-medium text-indigo-600 hover:text-indigo-500 dark:text-indigo-400">Back to sign in</Link>
            </div>
        );
    }

    return (
        <form onSubmit={handleSubmit} className="space-y-5">
            <p className="text-sm text-zinc-600 dark:text-zinc-400">
                Type the email address of your account, and we'll send you a link to set a new password.
            </p>
            <Input type="email" placeholder="Email" aria-label="Email" autoComplete="email" required
                value={email} onChange={e => setEmail(e.target.value)} />
            <button type="submit" disabled={busy}
                className="w-full rounded-lg bg-indigo-600 py-3 font-medium text-white transition-colors hover:bg-indigo-500 disabled:opacity-50">
                {busy ? "Sending…" : "Send the link"}
            </button>
            {error && <p className="text-center text-sm text-red-500">{error}</p>}
            <p className="text-center text-sm">
                <Link to="/login" className="font-medium text-indigo-600 hover:text-indigo-500 dark:text-indigo-400">Back to sign in</Link>
            </p>
        </form>
    );
}
