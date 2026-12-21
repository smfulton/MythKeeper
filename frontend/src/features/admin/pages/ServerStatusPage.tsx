import { type FormEvent, type ReactNode, useCallback, useEffect, useState } from "react";
import { AlertTriangle, CheckCircle2, MinusCircle, RefreshCw } from "lucide-react";

import { getErrorMessage } from "../../../api/client";
import {
    deleteError, findError, getEmailStatus, getErrors, getServerStatus,
    type EmailStatus, type ErrorGroup, type ServerStatus
} from "../services/adminApi";
import { formatBytes, isDiskLow, since } from "../utils/serverStatus";

const panel = "rounded-xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950";
const quietButton = `
    inline-flex items-center gap-2 rounded-md border border-zinc-300 px-3 py-1.5 text-sm text-zinc-700 hover:bg-zinc-100
    disabled:cursor-not-allowed disabled:opacity-50
    dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-900
`;

type Health = "ok" | "bad" | "off";

const icons: Record<Health, { icon: typeof CheckCircle2; color: string; label: string }> = {
    ok: { icon: CheckCircle2, color: "text-emerald-600 dark:text-emerald-400", label: "Working" },
    bad: { icon: AlertTriangle, color: "text-red-600 dark:text-red-400", label: "Needs attention" },
    off: { icon: MinusCircle, color: "text-zinc-400", label: "Off or not known" }
};

function Check({ name, health, children }: { name: string; health: Health; children: ReactNode }) {
    const { icon: Icon, color, label } = icons[health];
    return (
        <li className="flex gap-3">
            <Icon size={18} aria-label={label} className={`mt-0.5 shrink-0 ${color}`} />
            <div className="min-w-0">
                <p className="text-sm font-medium">{name}</p>
                <p className="text-sm text-zinc-600 dark:text-zinc-400">{children}</p>
            </div>
        </li>
    );
}

function when(iso: string): string {
    return new Date(iso).toLocaleString(undefined, { dateStyle: "medium", timeStyle: "short" });
}

function ErrorItem({ error, open, onDelete }: { error: ErrorGroup; open?: boolean; onDelete: (id: string) => void }) {
    return (
        <details open={open} className="group border-t border-zinc-200 py-3 first:border-t-0 dark:border-zinc-800">
            <summary className="cursor-pointer text-sm">
                <span className="break-words font-medium">{error.title}</span>
                <span className="mt-1 block break-words pl-4 text-xs text-zinc-500">
                    {error.source === "BROWSER" ? "Browser" : "Server"} · {error.place} · {error.times}×
                    {error.timesLastDay > 0 && ` (${error.timesLastDay} in the last day)`} · last {when(error.lastAt)}
                </span>
            </summary>
            <div className="mt-3 pl-4">
                <p className="text-xs text-zinc-500">First seen {when(error.firstAt)}</p>
                {error.detail && (
                    <pre className="mt-2 max-h-72 overflow-auto rounded-md bg-zinc-100 p-3 text-xs dark:bg-zinc-900">{error.detail}</pre>
                )}
                <button type="button" className={`${quietButton} mt-3`} onClick={() => onDelete(error.id)}
                    title="It comes back if it happens again">
                    Remove from the list
                </button>
            </div>
        </details>
    );
}

/** For whoever runs the server: does everything work, and what went wrong lately. */
export default function ServerStatusPage() {
    const [status, setStatus] = useState<ServerStatus | null>(null);
    const [readAt, setReadAt] = useState(0);
    const [email, setEmail] = useState<EmailStatus | null>(null);
    const [emailFailed, setEmailFailed] = useState(false);
    const [errors, setErrors] = useState<ErrorGroup[] | null>(null);
    const [loadError, setLoadError] = useState("");
    const [code, setCode] = useState("");
    const [found, setFound] = useState<{ happenedAt: string; error: ErrorGroup } | null>(null);
    const [problem, setProblem] = useState("");

    const load = useCallback(() => {
        // The mail server may take a while; the rest doesn't wait for it.
        getEmailStatus().then(result => { setEmail(result); setEmailFailed(false); }, () => setEmailFailed(true));
        return Promise.all([getServerStatus(), getErrors()])
            .then(([current, recent]) => {
                setStatus(current);
                setErrors(recent);
                setReadAt(Date.now());
                setLoadError("");
            })
            .catch(err => setLoadError(getErrorMessage(err, "Could not reach the server.")));
    }, []);

    useEffect(() => {
        void load();
    }, [load]);

    async function lookUp(event: FormEvent) {
        event.preventDefault();
        setProblem("");
        setFound(null);
        try {
            setFound(await findError(code.trim()));
        } catch (err) {
            setProblem(getErrorMessage(err, "Could not look that up."));
        }
    }

    async function remove(id: string) {
        setProblem("");
        try {
            await deleteError(id);
            setErrors(current => current?.filter(error => error.id !== id) ?? null);
            setFound(current => current?.error.id === id ? null : current);
        } catch (err) {
            setProblem(getErrorMessage(err, "Could not remove that."));
        }
    }

    const storage = status?.storage;
    const diskKnown = storage && storage.freeBytes !== null && storage.totalBytes !== null;
    const diskLow = diskKnown && isDiskLow(storage.freeBytes!, storage.totalBytes!);

    return (
        <div className="mx-auto max-w-3xl space-y-6">
            <div className="flex justify-end">
                <button type="button" className={quietButton} onClick={() => void load()}>
                    <RefreshCw size={14} /> Check again
                </button>
            </div>

            {loadError && <p role="alert" className="text-sm text-red-600 dark:text-red-400">{loadError}</p>}

            {status && storage && (
                <section className={panel}>
                    <h2 className="mb-4 text-lg font-semibold">Is everything working?</h2>
                    <ul className="space-y-4">
                        <Check name="Server" health="ok">Running for {since(status.startedAt, readAt)}, since {when(status.startedAt)}.</Check>
                        <Check name="Database" health="ok">
                            PostgreSQL {status.database.version}, {formatBytes(status.database.sizeBytes)}, answered in {status.database.answeredInMillis} ms.
                            {status.database.migration && ` Migration V${status.database.migration}.`}
                        </Check>
                        <Check name="File storage" health={storage.problem ? "bad" : "ok"}>
                            {storage.problem ? `${storage.problem}. The server's log says more.` : "A test file was written, read and deleted."}
                        </Check>
                        <Check name="Disk space" health={!diskKnown ? "off" : diskLow ? "bad" : "ok"}>
                            {diskKnown
                                ? `${formatBytes(storage.freeBytes!)} of ${formatBytes(storage.totalBytes!)} free${diskLow ? ": nearly full. Uploads and the database need room" : ""}.`
                                : "Not known for this kind of storage."}
                        </Check>
                        <Check name="Email" health={emailFailed || email?.problem ? "bad" : email?.on ? "ok" : "off"}>
                            {emailFailed ? "Could not be checked."
                                : !email ? "Checking…"
                                    : !email.on ? "Not set up, so nobody gets reminders, codes or password reset links."
                                        : email.problem ? `${email.problem}. The server's log says more.`
                                            : "The mail server lets the app sign in. Nothing was sent."}
                        </Check>
                    </ul>
                </section>
            )}

            {errors && (
                <section className={panel}>
                    <h2 className="text-lg font-semibold">Errors</h2>
                    <p className="mt-1 text-sm text-zinc-600 dark:text-zinc-400">
                        The last 30 days, {status?.errorsLastDay ?? 0} in the last day. Who they happened to isn&apos;t kept.
                        The server&apos;s log has the full message under the same code.
                    </p>

                    <form onSubmit={lookUp} className="mt-4 flex flex-wrap items-end gap-2">
                        <label className="text-sm">
                            <span className="mb-1 block text-zinc-600 dark:text-zinc-400">Find by error code</span>
                            <input value={code} onChange={event => setCode(event.target.value)} placeholder="K7P2-9QXA" maxLength={20}
                                className="w-40 rounded-md border border-zinc-300 bg-white px-3 py-1.5 font-mono text-sm uppercase placeholder:text-zinc-400 dark:border-zinc-700 dark:bg-zinc-900" />
                        </label>
                        <button type="submit" disabled={!code.trim()} className={quietButton}>Find</button>
                    </form>
                    {problem && <p role="alert" className="mt-2 text-sm text-red-600 dark:text-red-400">{problem}</p>}
                    {found && (
                        <div className="mt-3 rounded-lg border border-indigo-300 px-3 dark:border-indigo-800">
                            <p className="pt-3 text-sm">This one happened {when(found.happenedAt)}:</p>
                            <ErrorItem error={found.error} open onDelete={remove} />
                        </div>
                    )}

                    <div className="mt-4">
                        {errors.length === 0
                            ? <p className="text-sm text-zinc-500">No errors. Nothing went wrong that the server knows of.</p>
                            : errors.map(error => <ErrorItem key={error.id} error={error} onDelete={remove} />)}
                    </div>
                </section>
            )}
        </div>
    );
}
