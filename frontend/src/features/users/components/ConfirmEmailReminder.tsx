import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { X } from "lucide-react";

import { getEmailStatus } from "../services/emailApi";

/** On this device; Settings still says the address isn't confirmed. */
const DISMISSED_KEY = "mk.confirmEmail.dismissed";

/** On the dashboard until the address is confirmed: with a typo in it, a forgotten password can't be reset. */
export default function ConfirmEmailReminder() {
    const [email, setEmail] = useState<string | null>(null);

    useEffect(() => {
        let cancelled = false;
        getEmailStatus()
            .then(status => {
                // Again for another account, or after a change of address.
                if (!cancelled && status.available && !status.confirmed && localStorage.getItem(DISMISSED_KEY) !== status.email) {
                    setEmail(status.email);
                }
            })
            .catch(error => console.warn("Could not check the email address", error));
        return () => {
            cancelled = true;
        };
    }, []);

    if (email === null) {
        return null;
    }

    return (
        <div className="flex items-center justify-between gap-4 rounded-xl border border-amber-300 bg-amber-50 p-4 text-amber-900 dark:border-amber-800 dark:bg-amber-950 dark:text-amber-100">
            <p className="min-w-0 break-words text-sm">
                Is <strong className="break-all font-semibold">{email}</strong> right? Confirm it, so you can get back in if you forget your password.{" "}
                <Link to="/settings#email" className="font-medium underline">Confirm or change it</Link>
            </p>
            <button
                type="button"
                aria-label="Don't remind me"
                onClick={() => {
                    localStorage.setItem(DISMISSED_KEY, email);
                    setEmail(null);
                }}
                className="shrink-0 rounded p-1 hover:bg-amber-100 dark:hover:bg-amber-900"
            >
                <X size={18} aria-hidden="true" />
            </button>
        </div>
    );
}
