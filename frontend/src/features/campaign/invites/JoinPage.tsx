import { useEffect, useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";

import { getErrorMessage } from "../../../api/client";
import Restoring from "../../../components/Restoring";
import { useAuth } from "../../../contexts/AuthContext";
import { joinCampaign } from "../services/campaignService";
import { campaignPath, sectionPath } from "../utils/campaignPaths";
import { codeIn, getInvitation, joinPath, type Invitation } from "./invitation";

const link = "text-indigo-600 hover:text-indigo-500 dark:text-indigo-400";

/** Opened with a GM's invite link (/join#CODE), signed in or not. Signing in or up leads back here. */
export default function JoinPage() {
    const code = codeIn(useLocation().hash);
    const { user, loading } = useAuth();
    if (loading) {
        return <Restoring />;
    }
    // Asked again after signing in: only then the server can tell whether I'm in it already.
    return code
        ? <Invited key={`${code} ${user?.username ?? ""}`} code={code} />
        : <Problem text="This link has no invite code in it. Ask your GM to send it again." />;
}

function Problem({ text }: { text: string }) {
    return (
        <div className="space-y-4 text-center">
            <p role="alert" className="text-zinc-700 dark:text-zinc-300">{text}</p>
            <Link to="/dashboard" className={`text-sm ${link}`}>Go to MythKeeper</Link>
        </div>
    );
}

function Invited({ code }: { code: string }) {
    const { user, logout } = useAuth();
    const navigate = useNavigate();
    const [invitation, setInvitation] = useState<Invitation | null>(null);
    const [problem, setProblem] = useState("");
    const [joining, setJoining] = useState(false);
    const [error, setError] = useState("");

    useEffect(() => {
        let cancelled = false;
        getInvitation(code)
            .then(loaded => {
                if (!cancelled) {
                    setInvitation(loaded);
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setProblem(getErrorMessage(err, "Could not open this invite. Try again in a moment."));
                }
            });
        return () => {
            cancelled = true;
        };
    }, [code]);

    async function join() {
        setJoining(true);
        setError("");
        try {
            const campaign = await joinCampaign(code);
            // What a new player needs first is a character.
            void navigate(campaign.role === "PLAYER" ? sectionPath(campaign, "characters") : campaignPath(campaign), { replace: true });
        } catch (err) {
            setError(getErrorMessage(err, "Could not join this campaign."));
            setJoining(false);
        }
    }

    if (problem) {
        return <Problem text={problem} />;
    }
    if (!invitation) {
        return <p role="status" className="text-center text-sm text-zinc-500">Opening your invite...</p>;
    }

    const { campaignName, invitedBy, asGm, campaignId } = invitation;
    const state = { from: joinPath(code), notice: `You're joining ${campaignName}. Sign in or create an account first.` };

    return (
        <div className="space-y-6 text-center">
            <div>
                <p className="text-sm text-zinc-500">{invitedBy ? `${invitedBy} invited you to` : "You're invited to"}</p>
                <h2 className="mt-1 break-words text-2xl font-bold text-zinc-900 dark:text-zinc-100">{campaignName}</h2>
                {asGm && <p className="mt-1 text-sm text-zinc-500">You will help run it as a GM.</p>}
            </div>

            {campaignId ? (
                <div className="space-y-3">
                    <p className="text-sm text-zinc-500">You are already in this campaign.</p>
                    <Link to={campaignPath({ id: campaignId, name: campaignName })} className="btn btn-primary w-full justify-center">Open it</Link>
                </div>
            ) : user ? (
                <div className="space-y-3">
                    <button type="button" disabled={joining} onClick={() => void join()} className="btn btn-primary w-full justify-center">
                        {joining ? "Joining..." : "Join the campaign"}
                    </button>
                    {error && <p role="alert" className="text-sm text-red-500">{error}</p>}
                    <p className="text-sm text-zinc-500">
                        Signed in as {user.displayName}.{" "}
                        <button type="button" onClick={logout} className={link}>Not you?</button>
                    </p>
                </div>
            ) : (
                <div className="space-y-3">
                    <Link to="/register" state={state} className="btn btn-primary w-full justify-center">Create an account</Link>
                    <Link to="/login" state={state} className="btn btn-secondary w-full justify-center">I have an account</Link>
                </div>
            )}
        </div>
    );
}
