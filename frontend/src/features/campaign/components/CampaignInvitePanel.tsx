import { useEffect, useState } from "react";
import { Copy, Check, Trash2 } from "lucide-react";

import { getErrorMessage } from "../../../api/client";
import {
    createCampaignInvite,
    getCampaignInvites,
    revokeCampaignInvite
} from "../services/campaignService";
import type {
    CampaignInviteResponse,
    CampaignRole,
    CreateInviteRequest
} from "../types/campaign";

interface Props {
    campaignId: number;
    /** OWNER or DM; only the owner can issue or revoke DM invites. */
    myRole: CampaignRole;
}

const EXPIRY_OPTIONS = [
    { days: 1, label: "1 day" },
    { days: 7, label: "7 days" },
    { days: 30, label: "30 days" }
];

const selectClass = `
    rounded-md border border-zinc-300 bg-white px-2 py-2 text-sm text-zinc-900
    dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100
`;

export default function CampaignInvitePanel({ campaignId, myRole }: Props) {

    const isOwner = myRole === "OWNER";

    const [invites, setInvites] = useState<CampaignInviteResponse[]>([]);
    const [role, setRole] = useState<CreateInviteRequest["role"]>("PLAYER");
    const [expiresInDays, setExpiresInDays] = useState(7);
    const [creating, setCreating] = useState(false);
    const [error, setError] = useState("");
    const [copiedId, setCopiedId] = useState<number | null>(null);

    const [reloadKey, setReloadKey] = useState(0);
    const reload = () => setReloadKey(key => key + 1);

    useEffect(() => {
        let cancelled = false;

        getCampaignInvites(campaignId)
            .then(data => {
                if (!cancelled) {
                    setInvites(data);
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load invites."));
                }
            });

        return () => {
            cancelled = true;
        };
    }, [campaignId, reloadKey]);

    async function handleCreate() {
        setCreating(true);
        setError("");

        try {
            await createCampaignInvite(campaignId, { role, expiresInDays });
            reload();
        } catch (err) {
            setError(getErrorMessage(err, "Could not create an invite."));
        } finally {
            setCreating(false);
        }
    }

    async function handleRevoke(invite: CampaignInviteResponse) {
        if (!window.confirm(`Revoke invite ${invite.inviteCode}? Anyone holding it won't be able to join.`)) {
            return;
        }

        setError("");
        try {
            await revokeCampaignInvite(campaignId, invite.id);
            reload();
        } catch (err) {
            setError(getErrorMessage(err, "Could not revoke the invite."));
        }
    }

    async function handleCopy(invite: CampaignInviteResponse) {
        await navigator.clipboard.writeText(invite.inviteCode);
        setCopiedId(invite.id);
    }

    return (
        <div className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950">

            <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">
                Invite Players
            </h2>
            <p className="text-sm text-zinc-500">
                Share a code; it works until it expires or you revoke it.
            </p>

            <div className="mt-4 flex flex-wrap items-center gap-2">
                <select
                    value={role}
                    aria-label="Invite role"
                    onChange={e => setRole(e.target.value as CreateInviteRequest["role"])}
                    className={selectClass}
                >
                    <option value="PLAYER">Player</option>
                    {isOwner && <option value="DM">DM</option>}
                </select>

                <select
                    value={expiresInDays}
                    aria-label="Invite expiry"
                    onChange={e => setExpiresInDays(Number(e.target.value))}
                    className={selectClass}
                >
                    {EXPIRY_OPTIONS.map(option => (
                        <option key={option.days} value={option.days}>
                            {option.label}
                        </option>
                    ))}
                </select>

                <button
                    onClick={handleCreate}
                    disabled={creating}
                    className="rounded-md bg-indigo-600 px-4 py-2 text-sm text-white hover:bg-indigo-500 disabled:cursor-not-allowed disabled:opacity-50"
                >
                    {creating ? "Creating..." : "Generate Invite"}
                </button>
            </div>

            {error && <p className="mt-2 text-sm text-red-500">{error}</p>}

            <div className="mt-4 space-y-2">
                {invites.length === 0 ? (
                    <p className="text-sm text-zinc-500">No active invites.</p>
                ) : (
                    invites.map(invite => {
                        const canRevoke = isOwner || invite.role !== "DM";

                        return (
                            <div
                                key={invite.id}
                                className="flex items-center justify-between gap-2 rounded-lg bg-zinc-100 px-3 py-2 dark:bg-zinc-900"
                            >
                                <div className="min-w-0">
                                    <code className="font-mono text-sm font-semibold tracking-wider text-zinc-900 dark:text-zinc-100">
                                        {invite.inviteCode}
                                    </code>
                                    <p className="text-xs text-zinc-500">
                                        {invite.role}
                                        {invite.expiresAt &&
                                            ` · expires ${new Date(invite.expiresAt).toLocaleDateString()}`}
                                    </p>
                                </div>

                                <div className="flex shrink-0 gap-1">
                                    <button
                                        onClick={() => handleCopy(invite)}
                                        aria-label={`Copy invite ${invite.inviteCode}`}
                                        title="Copy code"
                                        className="rounded p-1.5 text-zinc-500 hover:bg-zinc-200 hover:text-zinc-900 dark:hover:bg-zinc-800 dark:hover:text-zinc-100"
                                    >
                                        {copiedId === invite.id ? <Check size={16} /> : <Copy size={16} />}
                                    </button>

                                    {canRevoke && (
                                        <button
                                            onClick={() => handleRevoke(invite)}
                                            aria-label={`Revoke invite ${invite.inviteCode}`}
                                            title="Revoke"
                                            className="rounded p-1.5 text-zinc-500 hover:bg-red-500/10 hover:text-red-500"
                                        >
                                            <Trash2 size={16} />
                                        </button>
                                    )}
                                </div>
                            </div>
                        );
                    })
                )}
            </div>
        </div>
    );
}
