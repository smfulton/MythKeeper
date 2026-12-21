import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { Archive, CheckCircle2, Copy, Download, Printer, RotateCcw, UserRoundCog } from "lucide-react";

import { getErrorMessage } from "../../../api/client";
import { duplicateCampaign, getCampaignMembers, setCampaignStatus, transferCampaign } from "../services/campaignService";
import type { CampaignMemberResponse, CampaignResponse, CampaignStatus } from "../types/campaign";
import { exportCampaign } from "../backup/services/backupApi";
import { backupFileName, saveFile } from "../backup/utils/backup";
import { campaignPath, printPath } from "../utils/campaignPaths";
import { statusLabel } from "../utils/campaignStatus";

interface Props {
    campaign: CampaignResponse;
    /** The campaign as the server now has it. */
    onChange: (campaign: CampaignResponse) => void;
}

const button = `
    flex items-center gap-1.5 rounded-md border border-zinc-300 px-3 py-1.5 text-sm text-zinc-700 hover:bg-zinc-100
    disabled:opacity-50 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800
`;

const input = `
    rounded-md border border-zinc-300 bg-white px-2 py-1.5 text-sm text-zinc-900
    dark:scheme-dark dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100
`;

/** A put-away campaign says so to everyone; GMs get completing, archiving, handing over and duplicating. */
export default function CampaignLifecycle({ campaign, onChange }: Props) {
    const navigate = useNavigate();
    const isOwner = campaign.role === "OWNER";
    const isGm = isOwner || campaign.role === "DM";
    const readOnly = campaign.status !== "ACTIVE";
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");
    const [open, setOpen] = useState<"transfer" | "duplicate" | null>(null);

    async function run(action: () => Promise<void>, failed: string) {
        setBusy(true);
        setError("");
        try {
            await action();
        } catch (err) {
            setError(getErrorMessage(err, failed));
        } finally {
            setBusy(false);
        }
    }

    function changeStatus(status: CampaignStatus) {
        const question = status === "ACTIVE"
            ? `Open "${campaign.name}" again? Everyone can change it again.`
            : `Mark "${campaign.name}" as ${statusLabel(status).toLowerCase()}? It becomes read-only for everyone until you open it again.`;
        if (window.confirm(question)) {
            run(async () => onChange(await setCampaignStatus(campaign.id, status)), "Could not change it.");
        }
    }

    return (
        <div className="space-y-3">
            {readOnly && (
                <div role="status" className="rounded-lg border border-amber-300 bg-amber-50 p-3 text-sm text-amber-900 dark:border-amber-800 dark:bg-amber-950 dark:text-amber-200">
                    <strong>{statusLabel(campaign.status)}</strong>
                    {campaign.statusChangedAt && <> since {new Date(campaign.statusChangedAt).toLocaleDateString(undefined, { dateStyle: "medium" })}</>}.
                    {" "}Everything here can be read, but nothing can be changed{isOwner ? " until you open it again." : "."}
                </div>
            )}

            <div className="flex flex-wrap items-center gap-2">
                <Link to={printPath(campaign)} className={button}>
                    <Printer size={16} /> Print
                </Link>
                {isGm && (
                    <>
                    {isOwner && !readOnly && (
                        <>
                            <button type="button" className={button} disabled={busy} onClick={() => changeStatus("COMPLETED")}>
                                <CheckCircle2 size={16} /> Mark completed
                            </button>
                            <button type="button" className={button} disabled={busy} onClick={() => changeStatus("ARCHIVED")}>
                                <Archive size={16} /> Archive
                            </button>
                        </>
                    )}
                    {isOwner && readOnly && (
                        <button type="button" className={button} disabled={busy} onClick={() => changeStatus("ACTIVE")}>
                            <RotateCcw size={16} /> Open again
                        </button>
                    )}
                    {isOwner && (
                        <button type="button" className={button} disabled={busy} aria-expanded={open === "transfer"}
                            onClick={() => setOpen(open === "transfer" ? null : "transfer")}>
                            <UserRoundCog size={16} /> Hand over
                        </button>
                    )}
                    <button type="button" className={button} disabled={busy} aria-expanded={open === "duplicate"}
                        onClick={() => setOpen(open === "duplicate" ? null : "duplicate")}>
                        <Copy size={16} /> Duplicate
                    </button>
                    <button type="button" className={button} disabled={busy}
                        title="Save everything a GM wrote as a file, to keep or to import again"
                        onClick={() => run(async () => saveFile(await exportCampaign(campaign.id), backupFileName(campaign.name)),
                            "Could not export it.")}>
                        <Download size={16} /> Export
                    </button>
                    </>
                )}
            </div>

            {open === "transfer" && (
                <TransferForm campaign={campaign} busy={busy}
                    onSubmit={username => run(async () => {
                        onChange(await transferCampaign(campaign.id, username));
                        setOpen(null);
                    }, "Could not hand it over.")} />
            )}
            {open === "duplicate" && (
                <DuplicateForm campaign={campaign} busy={busy}
                    onSubmit={name => run(async () => {
                        navigate(campaignPath(await duplicateCampaign(campaign.id, name)));
                    }, "Could not duplicate it.")} />
            )}
            {error && <p className="text-sm text-red-600 dark:text-red-400">{error}</p>}
        </div>
    );
}

function TransferForm({ campaign, busy, onSubmit }: { campaign: CampaignResponse; busy: boolean; onSubmit: (username: string) => void }) {
    const [members, setMembers] = useState<CampaignMemberResponse[] | null>(null);
    const [username, setUsername] = useState("");

    useEffect(() => {
        getCampaignMembers(campaign.id).then(setMembers).catch(() => setMembers([]));
    }, [campaign.id]);

    const others = (members ?? []).filter(member => member.role !== "OWNER");
    const chosen = others.find(member => member.username === username);

    return (
        <form
            className="flex flex-wrap items-center gap-2 rounded-lg bg-zinc-50 p-3 text-sm dark:bg-zinc-900"
            onSubmit={event => {
                event.preventDefault();
                if (chosen && window.confirm(`Hand "${campaign.name}" to ${chosen.displayName}? They become the owner and you stay on as a DM.`)) {
                    onSubmit(chosen.username);
                }
            }}
        >
            {members === null ? <span className="text-zinc-500">Loading members…</span>
                : others.length === 0 ? <span className="text-zinc-500">Invite someone first: there is nobody to hand it to.</span>
                : (
                    <>
                        <select className={input} aria-label="New owner" value={username} onChange={event => setUsername(event.target.value)}>
                            <option value="">Choose the new owner</option>
                            {others.map(member => (
                                <option key={member.username} value={member.username}>{member.displayName} ({member.role})</option>
                            ))}
                        </select>
                        <button type="submit" className="rounded-md bg-indigo-600 px-3 py-1.5 text-white hover:bg-indigo-500 disabled:opacity-50"
                            disabled={busy || !chosen}>
                            Hand over
                        </button>
                    </>
                )}
        </form>
    );
}

function DuplicateForm({ campaign, busy, onSubmit }: { campaign: CampaignResponse; busy: boolean; onSubmit: (name: string) => void }) {
    const [name, setName] = useState(`${campaign.name} (copy)`);
    return (
        <form
            className="space-y-2 rounded-lg bg-zinc-50 p-3 text-sm dark:bg-zinc-900"
            onSubmit={event => {
                event.preventDefault();
                onSubmit(name);
            }}
        >
            <p className="text-zinc-600 dark:text-zinc-400">
                Starts a new campaign of yours with this one's settings, locations, NPCs (without pictures), quests (all active again),
                lines and veils, and kinds of money. Members, characters, sessions, maps, handouts, loot, the schedule and journals stay here.
            </p>
            <div className="flex flex-wrap gap-2">
                <input className={`${input} min-w-64 flex-1`} aria-label="Name of the new campaign" maxLength={255}
                    value={name} onChange={event => setName(event.target.value)} />
                <button type="submit" className="rounded-md bg-indigo-600 px-3 py-1.5 text-white hover:bg-indigo-500 disabled:opacity-50" disabled={busy}>
                    Duplicate
                </button>
            </div>
        </form>
    );
}
