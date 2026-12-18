import { useEffect, useState } from "react";
import { ChevronDown, ChevronRight, LogOut, UserMinus } from "lucide-react";

import { getErrorMessage } from "../../../api/client";
import {
    getCampaignMembers,
    removeMember,
    updateMemberRole
} from "../services/campaignService";
import {
    canRemoveMember,
    type CampaignMemberResponse,
    type CampaignRole
} from "../types/campaign";

interface Props {
    campaignId: number;
    /** The signed-in user's role in this campaign. */
    myRole: CampaignRole;
    myUsername: string;
    /** Called after the signed-in user leaves the campaign. */
    /** A role changed or a member was removed. */
    onChanged: () => void;
    onLeft: () => void;
}

/**
 * Member list with management actions:
 * owner changes roles (DM/PLAYER) and removes anyone but themself,
 * DM removes players, and any non-owner can leave.
 */
export default function CampaignMembers({ campaignId, myRole, myUsername, onChanged, onLeft }: Props) {

    const [members, setMembers] = useState<CampaignMemberResponse[]>([]);
    const [loading, setLoading] = useState(true);
    const [expanded, setExpanded] = useState(true);
    const [error, setError] = useState("");
    const [busyUsername, setBusyUsername] = useState<string | null>(null);

    // Bumping this re-runs the fetch effect after a change.
    const [reloadKey, setReloadKey] = useState(0);
    const reload = () => setReloadKey(key => key + 1);

    useEffect(() => {
        let cancelled = false;

        getCampaignMembers(campaignId)
            .then(data => {
                if (!cancelled) {
                    setMembers(data);
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load members."));
                }
            })
            .finally(() => {
                if (!cancelled) {
                    setLoading(false);
                }
            });

        return () => {
            cancelled = true;
        };
    }, [campaignId, reloadKey]);

    async function run(username: string, action: () => Promise<void>, fallback: string) {
        setError("");
        setBusyUsername(username);
        try {
            await action();
        } catch (err) {
            setError(getErrorMessage(err, fallback));
        } finally {
            setBusyUsername(null);
        }
    }

    function handleRoleChange(member: CampaignMemberResponse, role: "DM" | "PLAYER") {
        run(member.username, async () => {
            await updateMemberRole(campaignId, member.username, role);
            reload();
            onChanged();
        }, "Could not change the role.");
    }

    function handleRemove(member: CampaignMemberResponse) {
        if (!window.confirm(`Remove ${member.displayName} from the campaign? Their characters stay, and other players can claim them.`)) {
            return;
        }
        run(member.username, async () => {
            await removeMember(campaignId, member.username);
            reload();
            onChanged();
        }, "Could not remove the member.");
    }

    function handleLeave() {
        if (!window.confirm("Leave this campaign? Your characters there are released, and you'll need a new invite to rejoin.")) {
            return;
        }
        run(myUsername, async () => {
            await removeMember(campaignId, myUsername);
            onLeft();
        }, "Could not leave the campaign.");
    }

    return (
        <div className="rounded-xl border border-zinc-200 bg-white shadow-sm dark:border-zinc-800 dark:bg-zinc-950">

            <button
                onClick={() => setExpanded(!expanded)}
                className="flex w-full items-center justify-between px-5 py-4 text-left"
            >
                <div>
                    <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">
                        Members
                    </h2>
                    <p className="text-sm text-zinc-500">
                        {loading
                            ? "Loading..."
                            : `${members.length} member${members.length !== 1 ? "s" : ""}`}
                    </p>
                </div>

                {expanded
                    ? <ChevronDown size={20} className="text-zinc-500" />
                    : <ChevronRight size={20} className="text-zinc-500" />}
            </button>

            {expanded && (
                <div className="space-y-3 border-t border-zinc-200 p-5 dark:border-zinc-800">

                    {error && <p className="text-sm text-red-500">{error}</p>}

                    {members.map(member => {
                        const isMe = member.username === myUsername;
                        const busy = busyUsername === member.username;
                        const canEditRole = myRole === "OWNER" && member.role !== "OWNER";
                        const canRemove = !isMe && canRemoveMember(myRole, member.role);

                        return (
                            <div
                                key={member.username}
                                className="flex flex-wrap items-center justify-between gap-x-3 gap-y-2 rounded-lg bg-zinc-100 px-4 py-3 dark:bg-zinc-900"
                            >
                                <div className="min-w-0">
                                    <p className="truncate font-medium text-zinc-900 dark:text-zinc-100">
                                        {member.displayName}
                                        {isMe && <span className="ml-1 text-xs text-zinc-500">(you)</span>}
                                    </p>
                                    <p className="truncate text-sm text-zinc-500">@{member.username}</p>
                                </div>

                                <div className="flex shrink-0 items-center gap-1">
                                    {canEditRole ? (
                                        <select
                                            value={member.role}
                                            disabled={busy}
                                            aria-label={`Role for ${member.displayName}`}
                                            onChange={e => handleRoleChange(member, e.target.value as "DM" | "PLAYER")}
                                            className="rounded-md border border-zinc-300 bg-white px-2 py-1 text-xs font-medium text-zinc-700 dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-300"
                                        >
                                            <option value="PLAYER">PLAYER</option>
                                            <option value="DM">DM</option>
                                        </select>
                                    ) : (
                                        <span className="rounded-full bg-zinc-200 px-3 py-1 text-xs font-medium text-zinc-700 dark:bg-zinc-800 dark:text-zinc-300">
                                            {member.role}
                                        </span>
                                    )}

                                    {canRemove && (
                                        <button
                                            onClick={() => handleRemove(member)}
                                            disabled={busy}
                                            aria-label={`Remove ${member.displayName}`}
                                            title="Remove from campaign"
                                            className="rounded p-1.5 text-zinc-500 hover:bg-red-500/10 hover:text-red-500 disabled:opacity-50"
                                        >
                                            <UserMinus size={16} />
                                        </button>
                                    )}
                                </div>
                            </div>
                        );
                    })}

                    {!loading && myRole !== "OWNER" && (
                        <button
                            onClick={handleLeave}
                            disabled={busyUsername === myUsername}
                            className="flex items-center gap-1 text-sm text-zinc-500 hover:text-red-500 disabled:opacity-50"
                        >
                            <LogOut size={14} />
                            Leave campaign
                        </button>
                    )}
                </div>
            )}
        </div>
    );
}
