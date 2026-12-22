import { useEffect, useState, type ReactNode } from "react";
import { Link, useLocation, useNavigate, useParams } from "react-router-dom";
import { Pencil, Printer } from "lucide-react";

import { getErrorMessage } from "../../../api/client";
import NotFound from "../../../components/NotFound";
import { useAuth } from "../../../contexts/AuthContext";
import { useShowInMenu } from "../../../contexts/CampaignMenuContext";
import { usePageTitle } from "../../../contexts/PageTitleContext";
import { getCampaign } from "../services/campaignService";

import CampaignDetailsForm from "../components/CampaignDetailsForm";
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
import CampaignLifecycle, { ReadOnlyNotice } from "../components/CampaignLifecycle";
import SinceLastSession from "../recent/components/SinceLastSession";
import CampaignMaps from "../maps/components/CampaignMaps";
import CampaignSafety from "../safety/components/CampaignSafety";
import CampaignSessionZero from "../sessionzero/components/CampaignSessionZero";
import RecentlyDeleted from "../trash/components/RecentlyDeleted";
import CampaignSchedule from "../schedule/components/CampaignSchedule";
import NextUp from "../schedule/components/NextUp";
import XCardNotice from "../safety/components/XCardNotice";
import CampaignQuests from "../quests/components/CampaignQuests";
import CampaignSearch from "../search/components/CampaignSearch";
import { searchTargetId, type SearchResultKind } from "../search/types/search";
import { useCurrentSlug } from "../hooks/useCurrentSlug";
import { itemPath, kindOfSection, livePath, printPath, sectionPath } from "../utils/campaignPaths";
import { findSection, type SectionPath } from "../utils/campaignSections";
import LiveBanner from "../live/components/LiveBanner";
import { startLiveSession } from "../live/services/liveApi";
import { useCampaignLive } from "../live/hooks/useCampaignLive";

import {
    canManageCampaign,
    type CampaignResponse
} from "../types/campaign";

const card = "rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950";

const smallButton = `
    flex items-center gap-1.5 rounded-md border border-zinc-300 px-3 py-1.5 text-sm text-zinc-700 hover:bg-zinc-100
    dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800
`;

/** Every page of a campaign but the live table and the character sheets. */
export default function CampaignWorkspace() {
    const { campaignId = "" } = useParams();
    // Another campaign is another page: nothing of the last one stays.
    return <Workspace key={campaignId} campaignId={campaignId} />;
}

function Workspace({ campaignId }: { campaignId: string }) {

    const { section, itemId } = useParams();
    const { state: linkState } = useLocation();
    const navigate = useNavigate();
    const { user } = useAuth();

    const [campaign, setCampaign] = useState<CampaignResponse | null>(null);
    const [loading, setLoading] = useState(true);
    const [loadError, setLoadError] = useState("");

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

    const canManage = campaign !== null && canManageCampaign(campaign.role);
    const page = campaign && findSection(section, canManage);

    useShowInMenu(campaign);
    usePageTitle(campaign ? (page?.path ? `${page.label} · ${campaign.name}` : campaign.name) : undefined);
    useCurrentSlug(campaign?.name);

    // Pages that were opened stay, hidden: what is half written survives a look at another page.
    const [opened, setOpened] = useState<SectionPath[]>([]);
    if (page && !opened.includes(page.path)) {
        setOpened([...opened, page.path]);
    }

    /** One page of the campaign, once it was opened. */
    const show = (path: SectionPath, content: ReactNode) => opened.includes(path)
        && <div key={path} hidden={page?.path !== path} className="space-y-6">{content}</div>;

    // Every page starts at its top, but for a link to an item.
    useEffect(() => {
        if (!itemId) {
            toTop();
        }
    }, [section, itemId]);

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
            toTop();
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

    if (!page) {
        return <NotFound />;
    }

    const active = campaign.status === "ACTIVE";
    const myUsername = user?.username ?? "";

    return (
        <div className="mx-auto w-full max-w-5xl space-y-6 p-0 sm:p-6">

            {focusKey && missingKey === focusKey && (
                <p role="status" className="rounded-md border border-zinc-300 p-3 text-sm text-zinc-600 dark:border-zinc-700 dark:text-zinc-400">
                    The item this link opens was deleted, or you can't see it.
                </p>
            )}

            {live.xCard && <XCardNotice key={live.xCard} campaignId={campaign.id} tapId={live.xCard} onClose={live.closeXCard} />}

            {page.path === "" && (
                <section>
                    <div className="flex flex-wrap items-center gap-3">
                        <h1 className="min-w-0 break-words text-3xl font-bold text-zinc-900 dark:text-zinc-100">{campaign.name}</h1>
                        <span className="rounded-full bg-zinc-200 px-3 py-1 text-xs font-medium text-zinc-700 dark:bg-zinc-800 dark:text-zinc-300">
                            {campaign.role}
                        </span>
                        <div className="ml-auto flex flex-wrap gap-2">
                            {canManage && active && (
                                <Link to={sectionPath(campaign, "settings")} className={smallButton}><Pencil size={16} /> Edit</Link>
                            )}
                            <Link to={printPath(campaign)} className={smallButton}><Printer size={16} /> Print</Link>
                        </div>
                    </div>
                    {campaign.system && <p className="mt-2 text-zinc-500">{campaign.system}</p>}
                    {campaign.description && (
                        <p className="mt-4 max-w-3xl whitespace-pre-line break-words text-zinc-600 dark:text-zinc-400">{campaign.description}</p>
                    )}
                </section>
            )}

            <ReadOnlyNotice campaign={campaign} />

            {/* On the overview always; elsewhere only while there is something to join, or starting failed. */}
            {(page.path === "" || liveSession || liveError) && (
                <LiveBanner
                    campaign={campaign}
                    session={liveSession}
                    canManage={canManage && active}
                    starting={liveStarting}
                    error={liveError}
                    onStartNext={() => startLive(null)}
                />
            )}

            {show("", (
                <>
                    <CampaignSearch campaignId={campaign.id} onSelect={jumpTo} />
                    <NextUp campaign={campaign} myUsername={myUsername} refreshKey={live.scheduleVersion + memberVersion} />
                    <SinceLastSession
                        campaignId={campaign.id}
                        version={`${live.session?.id ?? ""}-${live.entriesVersion}-${live.handoutsVersion}-${live.lootVersion}-${live.journalVersion}-${memberVersion}`}
                        onOpen={jumpTo}
                    />
                </>
            ))}

            {show("schedule", (
                <CampaignSchedule
                    campaignId={campaign.id}
                    canManage={canManage}
                    myUsername={myUsername}
                    refreshKey={live.scheduleVersion + memberVersion}
                />
            ))}

            {show("sessions", (
                <CampaignSessions
                    campaignId={campaign.id}
                    canManage={canManage}
                    myUsername={myUsername}
                    live={live}
                    onPlayLive={canManage && !liveSession && !liveStarting ? session => startLive(session.id) : undefined}
                    refreshKey={restoredVersion}
                />
            ))}

            {show("characters", (
                <CampaignCharacters
                    campaignId={campaign.id}
                    canManage={canManage}
                    myUsername={myUsername}
                    refreshKey={memberVersion + live.lootVersion /* also when characters change, as an award does */}
                />
            ))}

            {show("loot", (
                <CampaignLoot campaignId={campaign.id} canManage={canManage} version={`${live.lootVersion}-${memberVersion}`} />
            ))}

            {show("advancement", (
                <CampaignAdvancement campaignId={campaign.id} version={`${live.lootVersion}-${memberVersion}`} />
            ))}

            {show("journals", (
                <CampaignJournal campaignId={campaign.id} version={`${live.journalVersion}-${memberVersion}`} />
            ))}

            {show("quests", (
                <CampaignQuests
                    campaignId={campaign.id}
                    canManage={canManage}
                    refreshKey={npcVersion + locationVersion + restoredVersion}
                    focus={focusFor("QUEST")}
                />
            ))}

            {show("npcs", (
                <CampaignNpcs
                    campaignId={campaign.id}
                    canManage={canManage}
                    refreshKey={locationVersion + restoredVersion}
                    onChanged={() => setNpcVersion(version => version + 1)}
                    focus={focusFor("NPC")}
                />
            ))}

            {show("locations", (
                <CampaignLocations
                    campaignId={campaign.id}
                    canManage={canManage}
                    refreshKey={npcVersion + restoredVersion}
                    onChanged={() => setLocationVersion(version => version + 1)}
                    focus={focusFor("LOCATION")}
                />
            ))}

            {show("handouts", (
                <CampaignHandouts
                    campaignId={campaign.id}
                    canManage={canManage}
                    myUsername={myUsername}
                    refreshKey={live.handoutsVersion}
                />
            ))}

            {canManage && show("maps", <CampaignMaps campaignId={campaign.id} refreshKey={locationVersion} />)}

            {show("session-zero", (
                <>
                    <CampaignSessionZero
                        campaignId={campaign.id}
                        canManage={canManage}
                        readOnly={!active}
                        refreshKey={live.sessionZeroVersion + memberVersion}
                    />
                    <CampaignSafety campaignId={campaign.id} canManage={canManage} refreshKey={live.safetyVersion} />
                </>
            ))}

            {show("members", (
                <>
                    <CampaignMembers
                        campaignId={campaign.id}
                        myRole={campaign.role}
                        myUsername={myUsername}
                        onChanged={() => setMemberVersion(version => version + 1)}
                        onLeft={() => navigate("/campaigns", { replace: true })}
                    />
                    {canManage && <CampaignInvitePanel campaignId={campaign.id} myRole={campaign.role} />}
                </>
            ))}

            {canManage && show("settings", (
                <>
                    {active && (
                        <section className={card}>
                            <h2 className="mb-4 text-lg font-semibold text-zinc-900 dark:text-zinc-100">Campaign settings</h2>
                            <CampaignDetailsForm campaign={campaign} onSaved={setCampaign} />
                        </section>
                    )}
                    <section className={card}>
                        <h2 className="mb-4 text-lg font-semibold text-zinc-900 dark:text-zinc-100">Finish, hand over or copy</h2>
                        <CampaignLifecycle campaign={campaign} onChange={setCampaign} />
                    </section>
                    {active && (
                        <RecentlyDeleted
                            campaignId={campaign.id}
                            refreshKey={npcVersion + locationVersion + restoredVersion}
                            onRestored={() => setRestoredVersion(version => version + 1)}
                        />
                    )}
                </>
            ))}

        </div>
    );
}

/** The page scrolls inside the layout, not the window. */
function toTop() {
    document.querySelector("main")?.scrollTo({ top: 0 });
}
