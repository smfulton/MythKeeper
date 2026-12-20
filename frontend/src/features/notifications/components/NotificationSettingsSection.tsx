import { type FormEvent, useEffect, useState } from "react";

import { getErrorMessage } from "../../../api/client";
import {
    confirmEmail,
    getNotificationSettings,
    saveNotificationLevels,
    sendEmailCode
} from "../services/notificationApi";
import type { NotificationCategory, NotificationLevel, NotificationSettings } from "../types/notification";

const CATEGORIES: { category: NotificationCategory; label: string; hint: string }[] = [
    { category: "REMINDERS", label: "Session reminders", hint: "A day before a session starts, unless you said you can't come" },
    { category: "SCHEDULE", label: "Schedule", hint: "A session is planned, moved or cancelled, or your GM asks which date suits you" },
    { category: "HANDOUTS", label: "Handouts", hint: "Your GM gives you a handout" },
    { category: "MENTIONS", label: "Mentions and whispers", hint: "Someone writes @ and your name, or your character's, in the live chat, or whispers to you" },
    { category: "TURNS", label: "Your turn", hint: "It is your character's turn in combat" },
    { category: "MEMBERS", label: "New members", hint: "For GMs: someone joins with an invite code" }
];

interface Props {
    panelClass: string;
    inputClass: string;
    buttonClass: string;
    /** The account's time zone may have been filled in. */
    onConfirmed: () => void;
}

/** What I want to hear about, in the app and by email. Each change is saved at once. */
export default function NotificationSettingsSection({ panelClass, inputClass, buttonClass, onConfirmed }: Props) {
    const [settings, setSettings] = useState<NotificationSettings | null>(null);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");

    useEffect(() => {
        let cancelled = false;
        getNotificationSettings()
            .then(loaded => {
                if (!cancelled) {
                    setSettings(loaded);
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load your notification settings."));
                }
            });
        return () => {
            cancelled = true;
        };
    }, []);

    async function choose(category: NotificationCategory, level: NotificationLevel) {
        setSaving(true);
        setError("");
        try {
            setSettings(await saveNotificationLevels({ [category]: level }));
        } catch (err) {
            setError(getErrorMessage(err, "Could not save that."));
        } finally {
            setSaving(false);
        }
    }

    const emailOn = settings !== null && settings.emailAvailable && settings.emailConfirmed;

    return (
        <section className={panelClass}>
            <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Notifications</h2>
            <p className="text-sm text-zinc-500">
                They are behind the bell at the top of every page.
                {emailOn && ` Email goes to ${settings.email}, and only about what you haven't read after a few minutes.`}
            </p>

            {settings && (
                <table className="mt-4 w-full text-sm">
                    <thead>
                        <tr className="text-left text-xs text-zinc-500">
                            <th scope="col" className="pb-2 font-normal"><span className="sr-only">About</span></th>
                            <th scope="col" className="w-16 pb-2 text-center font-normal">In the app</th>
                            {emailOn && <th scope="col" className="w-16 pb-2 text-center font-normal">By email</th>}
                        </tr>
                    </thead>
                    <tbody>
                        {CATEGORIES.map(({ category, label, hint }) => {
                            const level = settings.levels[category];
                            return (
                                <tr key={category} className="border-t border-zinc-200 dark:border-zinc-800">
                                    <th scope="row" className="py-2 pr-3 text-left font-normal">
                                        <span className="block text-zinc-900 dark:text-zinc-100">{label}</span>
                                        <span className="block text-xs text-zinc-500">{hint}</span>
                                    </th>
                                    <td className="text-center">
                                        <input
                                            type="checkbox"
                                            aria-label={`${label} in the app`}
                                            checked={level !== "OFF"}
                                            disabled={saving}
                                            onChange={e => void choose(category, e.target.checked ? "APP" : "OFF")}
                                            className="size-4 accent-indigo-600"
                                        />
                                    </td>
                                    {emailOn && (
                                        <td className="text-center">
                                            <input
                                                type="checkbox"
                                                aria-label={`${label} by email`}
                                                checked={level === "EMAIL"}
                                                disabled={saving || level === "OFF"}
                                                onChange={e => void choose(category, e.target.checked ? "EMAIL" : "APP")}
                                                className="size-4 accent-indigo-600"
                                            />
                                        </td>
                                    )}
                                </tr>
                            );
                        })}
                    </tbody>
                </table>
            )}

            {error && <p className="mt-3 text-sm text-red-500">{error}</p>}

            {settings && !settings.emailAvailable && (
                <p className="mt-4 text-xs text-zinc-500">Email isn&apos;t set up on this server, so you only get them here.</p>
            )}
            {settings && settings.emailAvailable && !settings.emailConfirmed && (
                <ConfirmEmail
                    email={settings.email}
                    inputClass={inputClass}
                    buttonClass={buttonClass}
                    onConfirmed={confirmed => {
                        setSettings(confirmed);
                        onConfirmed();
                    }}
                />
            )}
        </section>
    );
}

interface ConfirmProps {
    email: string;
    inputClass: string;
    buttonClass: string;
    onConfirmed: (settings: NotificationSettings) => void;
}

/** Nothing is sent to an address before its owner has typed in a code from it. */
function ConfirmEmail({ email, inputClass, buttonClass, onConfirmed }: ConfirmProps) {
    const [sent, setSent] = useState(false);
    const [code, setCode] = useState("");
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");

    async function run(action: () => Promise<void>, fallback: string) {
        setBusy(true);
        setError("");
        try {
            await action();
        } catch (err) {
            setError(getErrorMessage(err, fallback));
        } finally {
            setBusy(false);
        }
    }

    const send = () => run(async () => {
        await sendEmailCode(Intl.DateTimeFormat().resolvedOptions().timeZone);
        setSent(true);
        setCode("");
    }, "Could not send the email.");

    function handleSubmit(event: FormEvent) {
        event.preventDefault();
        void run(async () => onConfirmed(await confirmEmail(code)), "Could not confirm your address.");
    }

    return (
        <div className="mt-4 border-t border-zinc-200 pt-4 dark:border-zinc-800">
            <h3 className="text-sm font-medium text-zinc-900 dark:text-zinc-100">By email too?</h3>
            {sent ? (
                <form onSubmit={handleSubmit} className="mt-2 space-y-3">
                    <label className="block text-sm">
                        <span className="text-zinc-600 dark:text-zinc-400">We sent a code to {email}. Type it in here:</span>
                        <input
                            value={code}
                            onChange={e => setCode(e.target.value)}
                            inputMode="numeric"
                            autoComplete="one-time-code"
                            maxLength={20}
                            required
                            className={inputClass}
                        />
                    </label>
                    <div className="flex flex-wrap items-center gap-3">
                        <button type="submit" disabled={busy || code.trim() === ""} className={buttonClass}>Confirm</button>
                        <button
                            type="button"
                            onClick={() => void send()}
                            disabled={busy}
                            className="text-sm text-indigo-600 hover:underline disabled:opacity-50 dark:text-indigo-400"
                        >
                            Send another code
                        </button>
                    </div>
                </form>
            ) : (
                <>
                    <p className="mt-1 text-sm text-zinc-500">
                        First confirm that {email} is yours, with a code we send there. Then you choose what you get by email.
                    </p>
                    <button type="button" onClick={() => void send()} disabled={busy} className={`mt-3 ${buttonClass}`}>
                        {busy ? "Sending..." : "Send me a code"}
                    </button>
                </>
            )}
            {error && <p className="mt-2 text-sm text-red-500">{error}</p>}
        </div>
    );
}
