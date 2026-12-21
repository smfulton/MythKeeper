import { type FormEvent, useEffect, useRef, useState } from "react";
import { useLocation } from "react-router-dom";

import { getErrorMessage } from "../../../api/client";
import {
    cancelEmailChange,
    confirmEmail,
    confirmEmailChange,
    getEmailStatus,
    requestEmailChange,
    sendEmailCode,
    type EmailStatus
} from "../services/emailApi";

interface Props {
    panelClass: string;
    inputClass: string;
    buttonClass: string;
    /** The address was confirmed or changed; the account's time zone may have been filled in too. */
    onConfirmed: () => void;
}

const linkButton = "text-sm text-indigo-600 hover:underline disabled:opacity-50 dark:text-indigo-400";

const labelText = "text-zinc-600 dark:text-zinc-400";

/** My email address: confirm it, or change it, each with a code sent to the address in question. */
export default function EmailSection({ panelClass, inputClass, buttonClass, onConfirmed }: Props) {
    const [status, setStatus] = useState<EmailStatus | null>(null);
    const [codeSent, setCodeSent] = useState(false);
    const [changing, setChanging] = useState(false);
    const [newEmail, setNewEmail] = useState("");
    const [password, setPassword] = useState("");
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");
    const [done, setDone] = useState("");

    const { hash } = useLocation();
    const section = useRef<HTMLElement>(null);

    useEffect(() => {
        let cancelled = false;
        getEmailStatus()
            .then(loaded => {
                if (!cancelled) {
                    setStatus(loaded);
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load your email address."));
                }
            });
        return () => {
            cancelled = true;
        };
    }, []);

    useEffect(() => {
        if (hash === "#email") {
            section.current?.scrollIntoView();
        }
    }, [hash]);

    async function run(action: () => Promise<void>, fallback: string) {
        setBusy(true);
        setError("");
        setDone("");
        try {
            await action();
        } catch (err) {
            setError(getErrorMessage(err, fallback));
        } finally {
            setBusy(false);
        }
    }

    const sendCode = () => run(async () => {
        await sendEmailCode(Intl.DateTimeFormat().resolvedOptions().timeZone);
        setCodeSent(true);
    }, "Could not send the email.");

    const confirm = (code: string) => run(async () => {
        setStatus(await confirmEmail(code));
        setCodeSent(false);
        setDone("Your address is confirmed.");
        onConfirmed();
    }, "Could not confirm your address.");

    const confirmChange = (code: string) => run(async () => {
        setStatus(await confirmEmailChange(code));
        setDone("Your email address was changed.");
        onConfirmed();
    }, "Could not change your address.");

    const cancelChange = () => run(async () => setStatus(await cancelEmailChange()), "Could not cancel that.");

    function closeForm() {
        setChanging(false);
        setNewEmail("");
        setPassword("");
        setError("");
    }

    function handleChange(event: FormEvent) {
        event.preventDefault();
        void run(async () => {
            setStatus(await requestEmailChange(newEmail.trim(), password));
            setCodeSent(false);
            closeForm();
        }, "Could not change your address.");
    }

    return (
        <section ref={section} id="email" className={`scroll-mt-6 ${panelClass}`}>
            <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Email address</h2>
            <p className="text-sm text-zinc-500">For resetting your password, and for notifications if you want them there.</p>

            {status && (
                <p className="mt-4 flex flex-wrap items-center gap-x-3 gap-y-1 text-sm">
                    <span className="min-w-0 break-all font-medium text-zinc-900 dark:text-zinc-100">{status.email}</span>
                    {status.confirmed
                        ? <span className="text-emerald-600 dark:text-emerald-400">Confirmed</span>
                        : <span className="text-amber-600 dark:text-amber-400">Not confirmed</span>}
                </p>
            )}

            {status && !status.available && (
                <p className="mt-3 text-xs text-zinc-500">
                    Email isn&apos;t set up on this server, so the address can&apos;t be confirmed or changed here.
                </p>
            )}

            {status?.available && status.newEmail && (
                <CodeForm
                    label={`We sent a code to ${status.newEmail}. Type it in here to make that your address:`}
                    busy={busy}
                    inputClass={inputClass}
                    buttonClass={buttonClass}
                    onSubmit={confirmChange}
                >
                    <button type="button" onClick={() => void cancelChange()} disabled={busy} className={linkButton}>
                        Keep {status.email}
                    </button>
                </CodeForm>
            )}

            {status?.available && !status.newEmail && !changing && (
                <>
                    {!status.confirmed && codeSent && (
                        <CodeForm
                            label={`We sent a code to ${status.email}. Type it in here:`}
                            busy={busy}
                            inputClass={inputClass}
                            buttonClass={buttonClass}
                            onSubmit={confirm}
                        >
                            <button type="button" onClick={() => void sendCode()} disabled={busy} className={linkButton}>
                                Send another code
                            </button>
                        </CodeForm>
                    )}
                    <div className="mt-3 flex flex-wrap items-center gap-3">
                        {!status.confirmed && !codeSent && (
                            <button type="button" onClick={() => void sendCode()} disabled={busy} className={buttonClass}>
                                {busy ? "Sending..." : "Send me a code to confirm it"}
                            </button>
                        )}
                        <button
                            type="button"
                            onClick={() => {
                                setChanging(true);
                                setError("");
                                setDone("");
                            }}
                            disabled={busy}
                            className={linkButton}
                        >
                            Change address
                        </button>
                    </div>
                </>
            )}

            {status?.available && !status.newEmail && changing && (
                <form onSubmit={handleChange} className="mt-4 space-y-3">
                    <label className="block text-sm">
                        <span className={labelText}>New email address</span>
                        <input
                            type="email"
                            autoComplete="email"
                            value={newEmail}
                            required
                            maxLength={255}
                            onChange={e => setNewEmail(e.target.value)}
                            className={inputClass}
                        />
                    </label>
                    <label className="block text-sm">
                        <span className={labelText}>Your password</span>
                        <input
                            type="password"
                            autoComplete="current-password"
                            value={password}
                            required
                            onChange={e => setPassword(e.target.value)}
                            className={inputClass}
                        />
                    </label>
                    <p className="text-xs text-zinc-500">
                        We send a code to the new address. Until you type it in, {status.email} stays yours.
                    </p>
                    <div className="flex flex-wrap items-center gap-3">
                        <button type="submit" disabled={busy || newEmail.trim() === "" || password === ""} className={buttonClass}>
                            {busy ? "Sending..." : "Send the code"}
                        </button>
                        <button type="button" onClick={closeForm} disabled={busy} className={linkButton}>Cancel</button>
                    </div>
                </form>
            )}

            {error && <p className="mt-3 text-sm text-red-500">{error}</p>}
            {done && <p className="mt-3 text-sm text-emerald-600 dark:text-emerald-400">{done}</p>}
        </section>
    );
}

interface CodeFormProps {
    label: string;
    busy: boolean;
    inputClass: string;
    buttonClass: string;
    onSubmit: (code: string) => Promise<void>;
    /** What else can be done instead. */
    children: React.ReactNode;
}

function CodeForm({ label, busy, inputClass, buttonClass, onSubmit, children }: CodeFormProps) {
    const [code, setCode] = useState("");

    function handleSubmit(event: FormEvent) {
        event.preventDefault();
        void onSubmit(code);
    }

    return (
        <form onSubmit={handleSubmit} className="mt-3 space-y-3">
            <label className="block text-sm">
                <span className={labelText}>{label}</span>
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
                {children}
            </div>
        </form>
    );
}
