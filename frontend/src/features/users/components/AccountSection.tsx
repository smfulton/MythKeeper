import { type FormEvent, useState } from "react";
import { Link } from "react-router-dom";
import { Download } from "lucide-react";

import { getErrorMessage } from "../../../api/client";
import { useAuth } from "../../../contexts/AuthContext";
import { saveFile } from "../../campaign/backup/utils/backup";
import { campaignPath } from "../../campaign/utils/campaignPaths";
import { deleteAccount, downloadMyData, getDeletionPreview, type DeletionPreview } from "../services/accountApi";

interface Props {
    panelClass: string;
    inputClass: string;
}

const quietButton = `
    inline-flex items-center gap-2 rounded-md border border-zinc-300 px-3 py-1.5 text-sm text-zinc-700 hover:bg-zinc-100
    disabled:cursor-not-allowed disabled:opacity-50
    dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-900
`;

const dangerButton = `
    rounded-md border border-red-300 px-3 py-1.5 text-sm text-red-700 hover:bg-red-50
    disabled:cursor-not-allowed disabled:opacity-50
    dark:border-red-900 dark:text-red-400 dark:hover:bg-red-950/40
`;

/** Take my data with me, or delete my account. */
export default function AccountSection({ panelClass, inputClass }: Props) {
    const { logout } = useAuth();
    const [preview, setPreview] = useState<DeletionPreview | null>(null);
    const [password, setPassword] = useState("");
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

    const download = () => run(async () => saveFile(await downloadMyData(), "mythkeeper-my-data.zip"), "Could not make the file.");

    const open = () => run(async () => setPreview(await getDeletionPreview()), "Could not check your campaigns.");

    function close() {
        setPreview(null);
        setPassword("");
        setError("");
    }

    async function handleDelete(event: FormEvent) {
        event.preventDefault();
        if (preview === null) {
            return;
        }
        setBusy(true);
        setError("");
        try {
            await deleteAccount(password, preview.willDelete.map(campaign => campaign.id));
            logout();
        } catch (err) {
            setError(getErrorMessage(err, "Could not delete your account."));
            // The campaigns may have changed since the list was made.
            await getDeletionPreview().then(setPreview).catch(again => console.warn("Could not check the campaigns again", again));
            setBusy(false);
        }
    }

    return (
        <section className={panelClass}>
            <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Your data and account</h2>

            <p className="mt-3 text-sm text-zinc-500">
                Download your profile, characters, journals, chat messages and answers, and each campaign you own as a file you
                can import again. Uploaded maps and pictures aren&apos;t in it.
            </p>
            <button type="button" onClick={() => void download()} disabled={busy} className={`mt-3 ${quietButton}`}>
                <Download size={16} aria-hidden="true" />
                Download my data
            </button>

            <div className="mt-5 border-t border-zinc-200 pt-4 dark:border-zinc-800">
                <h3 className="text-sm font-medium text-zinc-900 dark:text-zinc-100">Delete my account</h3>

                {preview === null && (
                    <>
                        <p className="mt-1 text-sm text-zinc-500">For good: nobody can bring it back. You see first what goes with it.</p>
                        <button type="button" onClick={() => void open()} disabled={busy} className={`mt-3 ${dangerButton}`}>
                            Delete my account...
                        </button>
                    </>
                )}

                {preview !== null && preview.mustHandOver.length > 0 && (
                    <div className="mt-2 space-y-3 text-sm text-zinc-600 dark:text-zinc-400">
                        <p>Others play in these campaigns of yours. Hand each one to another member, or delete it, first:</p>
                        <ul className="list-disc space-y-1 pl-6">
                            {preview.mustHandOver.map(campaign => (
                                <li key={campaign.id}>
                                    <Link to={campaignPath(campaign)} className="text-indigo-600 hover:underline dark:text-indigo-400">{campaign.name}</Link>
                                    {` (${campaign.otherMembers} other ${campaign.otherMembers === 1 ? "member" : "members"})`}
                                </li>
                            ))}
                        </ul>
                        <button type="button" onClick={close} className={quietButton}>Close</button>
                    </div>
                )}

                {preview !== null && preview.mustHandOver.length === 0 && (
                    <form onSubmit={handleDelete} className="mt-2 space-y-3 text-sm text-zinc-600 dark:text-zinc-400">
                        {preview.willDelete.length > 0 && (
                            <div className="rounded-lg border border-red-300 p-3 dark:border-red-900">
                                <p className="font-medium text-red-700 dark:text-red-400">These campaigns are deleted too, with everything in them:</p>
                                <ul className="mt-1 list-disc pl-6">
                                    {preview.willDelete.map(campaign => <li key={campaign.id}>{campaign.name}</li>)}
                                </ul>
                            </div>
                        )}
                        <p>
                            <strong className="font-medium text-zinc-900 dark:text-zinc-100">Deleted:</strong> your sign-in and email
                            address, notifications, private notes, and all your journal entries, shared ones too.
                        </p>
                        <p>
                            <strong className="font-medium text-zinc-900 dark:text-zinc-100">Stays in other people&apos;s campaigns:</strong> your
                            characters, for someone else to play, and what you wrote for the table, as &ldquo;Deleted user&rdquo;.
                        </p>
                        <label className="block">
                            <span>Your password</span>
                            <input
                                type="password"
                                autoComplete="current-password"
                                value={password}
                                required
                                onChange={e => setPassword(e.target.value)}
                                className={inputClass}
                            />
                        </label>
                        <div className="flex flex-wrap gap-2">
                            <button type="submit" disabled={busy || password === ""} className={dangerButton}>
                                {busy ? "Deleting..." : "Delete my account for good"}
                            </button>
                            <button type="button" onClick={close} disabled={busy} className={quietButton}>Cancel</button>
                        </div>
                    </form>
                )}
            </div>

            {error && <p className="mt-3 text-sm text-red-500">{error}</p>}
        </section>
    );
}
