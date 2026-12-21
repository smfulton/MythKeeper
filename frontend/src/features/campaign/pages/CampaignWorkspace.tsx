import { useEffect, useState } from "react";
import { Link, useLocation, useNavigate, useParams } from "react-router-dom";

import { getErrorMessage } from "../../../api/client";
import { useAuth } from "../../../contexts/AuthContext";
import { usePageTitle } from "../../../contexts/PageTitleContext";
import {
    deleteCampaign,
    getCampaign,
    updateCampaign
} from "../services/campaignService";

import CampaignMembers from "../components/CampaignMembers";
import CampaignInvitePanel from "../components/CampaignInvitePanel";
import CampaignCharacters from "../characters/components/CampaignCharacters";
import CampaignSessions from "../sessions/components/CampaignSessions";
import CampaignNpcs from "../npcs/components/CampaignNpcs";
import CampaignLocations from "../locations/components/CampaignLocations";
import CampaignHandouts from "../handouts/components/CampaignHandouts";
import CampaignLoot from "../loot/components/CampaignLoot";
import CampaignAdvancement from "../advancement/components/CampaignAdvancement";
import CampaignJournal from "../journal/components/CampaignJournal";
import CampaignLifecycle from "../components/CampaignLifecycle";
import SinceLastSession from "../recent/components/SinceLastSession";
import CampaignMaps from "../maps/components/CampaignMaps";
import CampaignSafety from "../safety/components/CampaignSafety";
import CampaignSessionZero from "../sessionzero/components/CampaignSessionZero";
import RecentlyDeleted from "../trash/components/RecentlyDeleted";
import CampaignSchedule from "../schedule/components/CampaignSchedule";
import XCardNotice from "../safety/components/XCardNotice";
import CampaignQuests from "../quests/components/CampaignQuests";
import CampaignSearch from "../search/components/CampaignSearch";
import { searchTargetId, type SearchResultKind } from "../search/types/search";
import { useCurrentSlug } from "../hooks/useCurrentSlug";
import { itemPath, kindOfSection, livePath } from "../utils/campaignPaths";
import LiveBanner from "../live/components/LiveBanner";
import { startLiveSession } from "../live/services/liveApi";
import { useCampaignLive } from "../live/hooks/useCampaignLive";

import {
    canManageCampaign,
    type CampaignResponse
} from "../types/campaign";

const inputClass = `
    w-full rounded-md border border-zinc-300 bg-white px-3 py-2 text-zinc-900
    dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100
`;

export default function CampaignWorkspace() {

    const { campaignId = "", section, itemId } = useParams();
    const { state: linkState } = useLocation();
    const navigate = useNavigate();
    const { user } = useAuth();

    const [campaign, setCampaign] = useState<CampaignResponse | null>(null);
    const [loading, setLoading] = useState(true);
    const [loadError, setLoadError] = useState("");

    const [editing, setEditing] = useState(false);
    const [saving, setSaving] = useState(false);
    const [saveError, setSaveError] = useState("");

    const [name, setName] = useState("");
    const [system, setSystem] = useState("");
    const [initiativeEnabled, setInitiativeEnabled] = useState(true);
    const [description, setDescription] = useState("");

    // NPCs, locations and quests show each other's names: a change in one refreshes the others.
    const [npcVersion, setNpcVersion] = useState(0);
    const [locationVersion, setLocationVersion] = useState(0);
    /** Bumped when something comes back from Recently deleted. */
    const [restoredVersion, setRestoredVersion] = useState(0);

    // A member who is removed gives up their characters.
    const [memberVersion, setMemberVersion] = useState(0);

    // The running live session, if any, and what is said in it while this page is open.
    const live = useCampaignLive(campaignId, campaign?.id === campaignId);
    const liveSession = live.session;
    const [liveStarting, setLiveStarting] = useState(false);
    const [liveError, setLiveError] = useState("");

    // The item this link opens, if any; panels that can hide items reveal it. Picking the same
    // search result again gives a new `jump`, so it is revealed again.
    const focusKind = kindOfSection(section);
    const jump = (linkState as { jump?: number } | null)?.jump ?? 0;
    const focusKey = focusKind && itemId ? `${focusKind}-${itemId}-${jump}` : null;
    const [missingKey, setMissingKey] = useState<string | null>(null);

    function jumpTo(kind: SearchResultKind, id: string) {
        if (campaign) {
            navigate(itemPath(campaign, kind, id), { state: { jump: Date.now() } });
        }
    }

    const focusFor = (kind: SearchResultKind) =>
        (focusKey && itemId && focusKind === kind ? { id: itemId, key: focusKey } : null);

    // The header shows the campaign's name instead of the generic "Campaign".
    usePageTitle(campaign?.name);
    useCurrentSlug(campaign?.name);

    // Scroll to the linked item and flash it, once its panel has loaded and revealed it.
    const loaded = campaign !== null;
    useEffect(() => {
        if (!loaded || !focusKey || !focusKind || !itemId) {
            return;
        }
        let tries = 0;
        const timer = window.setInterval(() => {
            const element = document.getElementById(searchTargetId(focusKind, itemId));
            tries += 1;
            if (!element) {
                if (tries === 50) {
                    window.clearInterval(timer);
                    setMissingKey(focusKey);
                }
                return;
            }
            window.clearInterval(timer);
            element.scrollIntoView({ behavior: "smooth", block: "center" });
            element.classList.remove("search-flash");
            void element.offsetWidth; // restart the animation when the same item is picked again
            element.classList.add("search-flash");
        }, 100);
        return () => window.clearInterval(timer);
    }, [loaded, focusKey, focusKind, itemId]);

    useEffect(() => {
        let cancelled = false;

        getCampaign(campaignId)
            .then(data => {
                if (cancelled) {
                    return;
                }
                setCampaign(data);
                resetForm(data);
            })
            .catch(err => {
                if (!cancelled) {
                    // A missing campaign and someone else's look the same: 404.
                    setLoadError(getErrorMessage(err, "Campaign not found"));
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
    }, [campaignId]);

    /** Starts a live session (from a log entry, or the next new one) and opens it. */
    async function startLive(gameSessionId: string | null) {
        if (!campaign) {
            return;
        }
        setLiveStarting(true);
        setLiveError("");
        try {
            await startLiveSession(campaignId, gameSessionId);
            navigate(livePath(campaign));
        } catch (err) {
            setLiveError(getErrorMessage(err, "Could not start the live session."));
            setLiveStarting(false);
            window.scrollTo({ top: 0, behavior: "smooth" });
        }
    }

    function resetForm(data: CampaignResponse) {
        setName(data.name);
        setSystem(data.system ?? "");
        setInitiativeEnabled(data.initiativeEnabled);
        setDescription(data.description ?? "");
    }

    async function handleSave() {
        if (!campaign) {
            return;
        }

        setSaving(true);
        setSaveError("");

        try {
            const updated = await updateCampaign(campaign.id, {
                name: name.trim(),
                system,
                description,
                initiativeEnabled
            });
            setCampaign(updated);
            resetForm(updated);
            setEditing(false);
        } catch (err) {
            setSaveError(getErrorMessage(err, "Could not save changes."));
        } finally {
            setSaving(false);
        }
    }

    function handleCancel() {
        if (campaign) {
            resetForm(campaign);
        }
        setSaveError("");
        setEditing(false);
    }

    async function handleDelete() {
        if (!campaign) {
            return;
        }

        const confirmed = window.confirm(
            `Delete "${campaign.name}"? This removes its members, invites, characters, sessions, schedule, loot, quests, NPCs and locations and cannot be undone.`
        );

        if (!confirmed) {
            return;
        }

        try {
            await deleteCampaign(campaign.id);
            navigate("/campaigns", { replace: true });
        } catch (err) {
            setSaveError(getErrorMessage(err, "Could not delete the campaign."));
        }
    }

    if (loading) {
        return <div className="p-6 text-zinc-500">Loading campaign...</div>;
    }

    if (!campaign) {
        return (
            <div className="p-6">
                <h1 className="text-xl font-semibold text-zinc-900 dark:text-zinc-100">
                    {loadError || "Campaign not found"}
                </h1>
                <Link
                    to="/campaigns"
                    className="mt-4 inline-block text-sm text-zinc-500 hover:text-zinc-900 dark:hover:text-zinc-100"
                >
                    Return to campaigns
                </Link>
            </div>
        );
    }

    const canManage = canManageCampaign(campaign.role);
    const isOwner = campaign.role === "OWNER";

    return (
        <div className="mx-auto w-full max-w-7xl space-y-8 p-6">

            <Link
                to="/campaigns"
                className="text-sm text-zinc-500 hover:text-zinc-900 dark:hover:text-zinc-100"
            >
                ← All campaigns
            </Link>

            {focusKey && missingKey === focusKey && (
                <p role="status" className="rounded-md border border-zinc-300 p-3 text-sm text-zinc-600 dark:border-zinc-700 dark:text-zinc-400">
                    The item this link opens was deleted, or you can't see it.
                </p>
            )}

            {live.xCard && <XCardNotice key={live.xCard} campaignId={campaign.id} tapId={live.xCard} onClose={live.closeXCard} />}

            <section>
                {editing && canManage ? (
                    <div className="space-y-4">
                        <input
                            value={name}
                            maxLength={255}
                            onChange={e => setName(e.target.value)}
                            className={inputClass}
                            placeholder="Campaign Name"
                        />

                        <input
                            value={system}
                            maxLength={100}
                            onChange={e => setSystem(e.target.value)}
                            className={inputClass}
                            placeholder="Game System"
                        />

                        <textarea
                            rows={6}
                            value={description}
                            onChange={e => setDescription(e.target.value)}
                            className={inputClass}
                            placeholder="Campaign Description"
                        />

                        <label className="flex items-center gap-2 text-sm text-zinc-700 dark:text-zinc-300">
                            <input type="checkbox" checked={initiativeEnabled} onChange={e => setInitiativeEnabled(e.target.checked)} />
                            Use initiative and turns at the live table
                        </label>

                        {saveError && <p className="text-sm text-red-500">{saveError}</p>}

                        <div className="flex flex-wrap gap-2">
                            <button
                                onClick={handleSave}
                                disabled={saving || name.trim().length === 0}
                                className="rounded-md bg-indigo-600 px-4 py-2 text-white hover:bg-indigo-500 disabled:cursor-not-allowed disabled:opacity-50"
                            >
                                {saving ? "Saving..." : "Save Changes"}
                            </button>

                            <button
                                onClick={handleCancel}
                                className="rounded-md border border-zinc-300 px-4 py-2 dark:border-zinc-700"
                            >
                                Cancel
                            </button>

                            {isOwner && (
                                <button
                                    onClick={handleDelete}
                                    className="ml-auto rounded-md bg-red-600 px-4 py-2 text-white hover:bg-red-500"
                                >
                                    Delete Campaign
                                </button>
                            )}
                        </div>
                    </div>
                ) : (
                    <>
                        <div className="flex flex-wrap items-center gap-3">
                            <h1 className="text-3xl font-bold text-zinc-900 dark:text-zinc-100">
                                {campaign.name}
                            </h1>
                            <span className="rounded-full bg-zinc-200 px-3 py-1 text-xs font-medium text-zinc-700 dark:bg-zinc-800 dark:text-zinc-300">
                                {campaign.role}
                            </span>
                        </div>

                        {campaign.system && (
                            <p className="mt-2 text-zinc-500">{campaign.system}</p>
                        )}

                        {campaign.description && (
                            <p className="mt-4 max-w-3xl whitespace-pre-line text-zinc-600 dark:text-zinc-400">
                                {campaign.description}
                            </p>
                        )}

                        {saveError && <p className="mt-2 text-sm text-red-500">{saveError}</p>}

                        {canManage && campaign.status === "ACTIVE" && (
                            <button
                                onClick={() => setEditing(true)}
                                className="mt-4 rounded-md bg-indigo-600 px-4 py-2 text-white hover:bg-indigo-500"
                            >
                                Edit Campaign
                            </button>
                        )}
                    </>
                )}
            </section>

            {!editing && <CampaignLifecycle campaign={campaign} onChange={setCampaign} />}

            <LiveBanner
                campaign={campaign}
                session={liveSession}
                canManage={canManage && campaign.status === "ACTIVE"}
                starting={liveStarting}
                error={liveError}
                onStartNext={() => startLive(null)}
            />

            <CampaignSearch campaignId={campaign.id} onSelect={jumpTo} />

            <SinceLastSession
                campaignId={campaign.id}
                version={`${live.session?.id ?? ""}-${live.entriesVersion}-${live.handoutsVersion}-${live.lootVersion}-${live.journalVersion}-${memberVersion}`}
                onOpen={jumpTo}
            />

            <div className="grid gap-6 xl:grid-cols-3">

                <div className="space-y-6 xl:col-span-2">
                    <CampaignSchedule
                        campaignId={campaign.id}
                        canManage={canManage}
                        myUsername={user?.username ?? ""}
                        refreshKey={live.scheduleVersion + memberVersion}
                    />
                    <CampaignCharacters
                        campaignId={campaign.id}
                        canManage={canManage}
                        myUsername={user?.username ?? ""}
                        refreshKey={memberVersion + live.lootVersion /* also when characters change, as an award does */}
                    />
                    <CampaignLoot
                        campaignId={campaign.id}
                        canManage={canManage}
                        version={`${live.lootVersion}-${memberVersion}`}
                    />
                    <CampaignAdvancement
                        campaignId={campaign.id}
                        version={`${live.lootVersion}-${memberVersion}`}
                    />
                    <CampaignJournal
                        campaignId={campaign.id}
                        version={`${live.journalVersion}-${memberVersion}`}
                    />
                    <CampaignSessions
                        campaignId={campaign.id}
                        canManage={canManage}
                        myUsername={user?.username ?? ""}
                        live={live}
                        onPlayLive={canManage && !liveSession && !liveStarting ? session => startLive(session.id) : undefined}
                        refreshKey={restoredVersion}
                    />
                    <CampaignQuests
                        campaignId={campaign.id}
                        canManage={canManage}
                        refreshKey={npcVersion + locationVersion + restoredVersion}
                        focus={focusFor("QUEST")}
                    />
                    <CampaignNpcs
                        campaignId={campaign.id}
                        canManage={canManage}
                        refreshKey={locationVersion + restoredVersion}
                        onChanged={() => setNpcVersion(version => version + 1)}
                        focus={focusFor("NPC")}
                    />
                    <CampaignLocations
                        campaignId={campaign.id}
                        canManage={canManage}
                        refreshKey={npcVersion + restoredVersion}
                        onChanged={() => setLocationVersion(version => version + 1)}
                        focus={focusFor("LOCATION")}
                    />
                    <CampaignHandouts
                        campaignId={campaign.id}
                        canManage={canManage}
                        myUsername={user?.username ?? ""}
                        refreshKey={live.handoutsVersion}
                    />
                    {canManage && (
                        <CampaignMaps campaignId={campaign.id} refreshKey={locationVersion} />
                    )}
                </div>

                <div className="space-y-6">
                    <CampaignSessionZero
                        campaignId={campaign.id}
                        canManage={canManage}
                        readOnly={campaign.status !== "ACTIVE"}
                        refreshKey={live.sessionZeroVersion + memberVersion}
                    />
                    <CampaignSafety campaignId={campaign.id} canManage={canManage} refreshKey={live.safetyVersion} />
                    <CampaignMembers
                        campaignId={campaign.id}
                        myRole={campaign.role}
                        myUsername={user?.username ?? ""}
                        onChanged={() => setMemberVersion(version => version + 1)}
                        onLeft={() => navigate("/campaigns", { replace: true })}
                    />
                    {canManage && campaign.status === "ACTIVE" && (
                        <RecentlyDeleted
                            campaignId={campaign.id}
                            refreshKey={npcVersion + locationVersion + restoredVersion}
                            onRestored={() => setRestoredVersion(version => version + 1)}
                        />
                    )}

                    {canManage && (
                        <CampaignInvitePanel
                            campaignId={campaign.id}
                            myRole={campaign.role}
                        />
                    )}
                </div>
            </div>

        </div>
    );
}

