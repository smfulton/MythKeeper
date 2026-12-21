import { useEffect, useState } from "react";
import { MonitorSmartphone } from "lucide-react";

import { getErrorMessage } from "../../../api/client";
import { useAuth } from "../../../contexts/AuthContext";
import { ago } from "../../notifications/utils/notifications";
import { getDevices, signOutDevice, signOutEverywhere, type SignedInDevice } from "../services/userService";

interface Props {
    panelClass: string;
}

const quietButton = `
    rounded-md border border-zinc-300 px-3 py-1.5 text-sm text-zinc-700 hover:bg-zinc-100
    disabled:cursor-not-allowed disabled:opacity-50
    dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-900
`;

const dangerButton = `
    rounded-md border border-red-300 px-3 py-1.5 text-sm text-red-700 hover:bg-red-50
    disabled:cursor-not-allowed disabled:opacity-50
    dark:border-red-900 dark:text-red-400 dark:hover:bg-red-950/40
`;

function signedInOn(device: SignedInDevice): string {
    return new Date(device.signedInAt).toLocaleDateString(undefined, { day: "numeric", month: "short", year: "numeric" });
}

interface Loaded {
    devices: SignedInDevice[];
    /** When, to say how long ago each was used. */
    at: number;
}

async function load(): Promise<Loaded> {
    return { devices: await getDevices(), at: Date.now() };
}

/** Where I am signed in, with a way to sign each one out, or all of them. */
export default function DevicesSection({ panelClass }: Props) {
    const { logout } = useAuth();
    const [loaded, setLoaded] = useState<Loaded | null>(null);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");

    useEffect(() => {
        let cancelled = false;
        load()
            .then(result => {
                if (!cancelled) {
                    setLoaded(result);
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load your signed-in devices."));
                }
            });
        return () => {
            cancelled = true;
        };
    }, []);

    async function run(signOut: () => Promise<void>) {
        setBusy(true);
        setError("");
        try {
            await signOut();
        } catch (err) {
            setError(getErrorMessage(err, "Could not sign that out."));
        }
        // Also after a failure: the device may have signed out by itself meanwhile.
        try {
            setLoaded(await load());
        } catch (err) {
            console.warn("Could not load the devices again", err);
        } finally {
            setBusy(false);
        }
    }

    async function everywhere() {
        if (!window.confirm("Sign out on every device, including this one?")) {
            return;
        }
        setBusy(true);
        setError("");
        try {
            await signOutEverywhere(false);
            logout();
        } catch (err) {
            setError(getErrorMessage(err, "Could not sign out everywhere."));
            setBusy(false);
        }
    }

    const others = loaded?.devices.filter(device => !device.current).length ?? 0;

    return (
        <section className={panelClass}>
            <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Signed-in devices</h2>
            <p className="text-sm text-zinc-500">
                If you don&apos;t recognise one, sign it out and change your password.
            </p>

            {loaded === null && !error && <p className="mt-4 text-sm text-zinc-500">Loading...</p>}

            {loaded !== null && (
                <ul className="mt-4 divide-y divide-zinc-200 dark:divide-zinc-800">
                    {loaded.devices.map(device => {
                        const name = device.name ?? "Unknown device";
                        return (
                            <li key={device.id} className="flex items-center gap-3 py-3">
                                <MonitorSmartphone size={18} aria-hidden="true" className="shrink-0 text-zinc-400" />
                                <div className="min-w-0 flex-1 text-sm">
                                    <p className="font-medium text-zinc-900 dark:text-zinc-100">{name}</p>
                                    <p className="text-zinc-500">
                                        {device.current
                                            ? <span className="text-emerald-600 dark:text-emerald-400">This device</span>
                                            : `Last used ${ago(device.lastSeenAt, loaded.at)}`}
                                        {" \u00b7 "}signed in {signedInOn(device)}
                                    </p>
                                </div>
                                {!device.current && (
                                    <button
                                        type="button"
                                        disabled={busy}
                                        aria-label={`Sign out ${name}`}
                                        onClick={() => run(() => signOutDevice(device.id))}
                                        className={quietButton}
                                    >
                                        Sign out
                                    </button>
                                )}
                            </li>
                        );
                    })}
                </ul>
            )}

            {error && <p className="mt-3 text-sm text-red-500">{error}</p>}

            {loaded !== null && (
                <div className="mt-3 flex flex-wrap gap-2">
                    {others > 0 && (
                        <button type="button" disabled={busy} onClick={() => run(() => signOutEverywhere(true))} className={quietButton}>
                            Sign out other devices
                        </button>
                    )}
                    <button type="button" disabled={busy} onClick={everywhere} className={dangerButton}>
                        Sign out everywhere
                    </button>
                </div>
            )}
        </section>
    );
}
