import { useEffect, useRef, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { Map as MapIcon, Maximize, Minus, Plus, Radio, Square, Users } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import { useAuth } from "../../../../contexts/AuthContext";
import { usePageTitle } from "../../../../contexts/PageTitleContext";
import { getCharacters } from "../../characters/services/characterApi";
import type { PlayerCharacterResponse } from "../../characters/types/character";
import { useMapImage } from "../../maps/hooks/useMapImage";
import { getMaps } from "../../maps/services/mapApi";
import type { CampaignMapResponse } from "../../maps/types/map";
import { getNpcs } from "../../npcs/services/npcApi";
import type { NpcResponse } from "../../npcs/types/npc";
import { getCampaign } from "../../services/campaignService";
import { canManageCampaign, type CampaignResponse } from "../../types/campaign";

import ChatDock from "../components/table/ChatDock";
import MapPicker from "../components/table/MapPicker";
import MapViewer, { type MapViewerHandle } from "../components/table/MapViewer";
import TablePanel from "../components/table/TablePanel";
import { useLiveSocket, type LiveConnection } from "../hooks/useLiveSocket";
import { endLiveSession, getLiveState, getSpeakers, postLiveMessage, showMap, startLiveSession } from "../services/liveApi";
import { useStoredFlag } from "../utils/storage";
import type {
    LiveEvent,
    LiveMapResponse,
    LiveMessageResponse,
    LiveStateResponse,
    SpeakAs,
    SpeakerOption
} from "../types/live";

/** Adds messages, skipping ones already shown (a message can arrive both from the POST and the socket). */
function merge(existing: LiveMessageResponse[], incoming: LiveMessageResponse[]): LiveMessageResponse[] {
    const byId = new Map(existing.map(message => [message.id, message]));
    for (const message of incoming) {
        byId.set(message.id, message);
    }
    return [...byId.values()].sort((a, b) => a.id - b.id);
}

/** Keys typed into a box, a list or a button's own handling are not shortcuts. */
function isTyping(target: EventTarget | null): boolean {
    return target instanceof HTMLElement
        && (target.isContentEditable || ["INPUT", "TEXTAREA", "SELECT"].includes(target.tagName));
}

const CONNECTION_LABELS: Record<LiveConnection, { label: string; dot: string }> = {
    connecting: { label: "Connecting…", dot: "bg-amber-400" },
    connected: { label: "Live", dot: "bg-emerald-500" },
    disconnected: { label: "Reconnecting…", dot: "bg-red-500" }
};

const toolButton = `
    rounded-md border border-zinc-300 p-1.5 text-zinc-600 hover:bg-zinc-100 hover:text-zinc-900
    dark:border-zinc-700 dark:text-zinc-400 dark:hover:bg-zinc-800 dark:hover:text-zinc-100
`;

/**
 * The tabletop: a top bar, the party on the left, the shared map in the middle and chat
 * with dice in the bottom-right corner. Shortcuts: F fit, + / - zoom, C chat, [ party panel.
 */
export default function LiveSessionPage() {

    const { id } = useParams();
    const campaignId = Number(id);
    const { user } = useAuth();

    const [campaign, setCampaign] = useState<CampaignResponse | null>(null);
    const [state, setState] = useState<LiveStateResponse | null>(null);
    const [loadError, setLoadError] = useState("");
    const [reloadKey, setReloadKey] = useState(0);
    const [actionError, setActionError] = useState("");
    const [busy, setBusy] = useState(false);

    const [speakers, setSpeakers] = useState<SpeakerOption[]>([]);
    const [characters, setCharacters] = useState<PlayerCharacterResponse[]>([]);
    const [npcs, setNpcs] = useState<NpcResponse[]>([]);
    const [maps, setMaps] = useState<CampaignMapResponse[]>([]);

    /** GM only: a map previewed on this screen; undefined follows what the players see. */
    const [preview, setPreview] = useState<number | null | undefined>(undefined);

    const [panelCollapsed, setPanelCollapsed] = useStoredFlag("mk.live.panelCollapsed", window.innerWidth < 768);
    const [chatOpen, setChatOpen] = useStoredFlag("mk.live.chatOpen", true);
    /** The newest message id seen before the chat was closed, for the unread count. */
    const [seenId, setSeenId] = useState(0);

    const viewer = useRef<MapViewerHandle>(null);

    usePageTitle(campaign ? `${campaign.name} · Live` : undefined);

    useEffect(() => {
        let cancelled = false;

        Promise.all([getCampaign(campaignId), getLiveState(campaignId), getSpeakers(campaignId), getCharacters(campaignId), getNpcs(campaignId)])
            .then(async ([campaignData, liveState, speakerOptions, characterList, npcList]) => {
                const mapList = canManageCampaign(campaignData.role) ? await getMaps(campaignId) : [];
                if (!cancelled) {
                    setCampaign(campaignData);
                    setState(liveState);
                    setSpeakers(speakerOptions);
                    setCharacters(characterList);
                    setNpcs(npcList);
                    setMaps(mapList);
                    setLoadError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setLoadError(getErrorMessage(err, "Could not open the live session."));
                }
            });

        return () => {
            cancelled = true;
        };
    }, [campaignId, reloadKey]);

    function handleEvent(event: LiveEvent) {
        if (event.type === "MESSAGE" && event.message) {
            const message = event.message;
            setState(current => current?.session?.id === message.liveSessionId
                ? { ...current, messages: merge(current.messages, [message]) }
                : current);
        } else if (event.type === "MAP_CHANGED" && event.session) {
            const session = event.session;
            setState(current => current?.session?.id === session.id ? { ...current, session } : current);
            // A GM previewing the map that is now shown goes back to following the table.
            setPreview(current => (current === (session.activeMap?.id ?? null) ? undefined : current));
        } else {
            // Started or ended: reload to pick up the new state.
            setReloadKey(key => key + 1);
        }
    }

    // Reload on every (re)connect, to catch anything missed while offline.
    const connection = useLiveSocket(campaignId, handleEvent, () => setReloadKey(key => key + 1));

    const isGm = campaign ? canManageCampaign(campaign.role) : false;
    const session = state?.session ?? null;
    const messages = state?.messages ?? [];
    const lastId = messages.length > 0 ? messages[messages.length - 1].id : 0;
    const unread = chatOpen ? 0 : messages.filter(message => message.id > seenId).length;

    const activeMap = session?.activeMap ?? null;
    const previewMap = preview == null ? null : maps.find(map => map.id === preview) ?? null;
    const viewedMap: LiveMapResponse | null = isGm && preview !== undefined
        ? (previewMap && { id: previewMap.id, name: previewMap.name, width: previewMap.width, height: previewMap.height })
        : activeMap;
    const image = useMapImage(campaignId, viewedMap?.id ?? null);

    function openChat(open: boolean) {
        if (!open) {
            setSeenId(lastId);
        }
        setChatOpen(open);
    }

    // Keyboard shortcuts. Kept in a ref so the listener is added once.
    const shortcuts = useRef<(event: KeyboardEvent) => void>(() => {});
    useEffect(() => {
        shortcuts.current = (event: KeyboardEvent) => {
            if (isTyping(event.target) || event.ctrlKey || event.metaKey || event.altKey) {
                return;
            }
            const key = event.key.toLowerCase();
            if (key === "f") {
                viewer.current?.fit();
            } else if (key === "+" || key === "=") {
                viewer.current?.zoomBy(1.25);
            } else if (key === "-" || key === "_") {
                viewer.current?.zoomBy(0.8);
            } else if (key === "c") {
                openChat(!chatOpen);
            } else if (key === "[") {
                setPanelCollapsed(collapsed => !collapsed);
            } else {
                return;
            }
            event.preventDefault();
        };
    });
    useEffect(() => {
        const listener = (event: KeyboardEvent) => shortcuts.current(event);
        window.addEventListener("keydown", listener);
        return () => window.removeEventListener("keydown", listener);
    }, []);

    async function send(text: string, speakAs: SpeakAs | null): Promise<string | null> {
        try {
            const message = await postLiveMessage(campaignId, text, speakAs);
            setState(current => current ? { ...current, messages: merge(current.messages, [message]) } : current);
            return null;
        } catch (err) {
            return getErrorMessage(err, "Could not send that.");
        }
    }

    async function handleShowMap(mapId: number | null) {
        setBusy(true);
        setActionError("");
        try {
            const updated = await showMap(campaignId, mapId);
            setState(current => current ? { ...current, session: updated } : current);
            setPreview(undefined);
        } catch (err) {
            setActionError(getErrorMessage(err, "Could not show that map."));
        } finally {
            setBusy(false);
        }
    }

    async function handleStart() {
        setBusy(true);
        setActionError("");
        try {
            setState(await startLiveSession(campaignId, null));
        } catch (err) {
            setActionError(getErrorMessage(err, "Could not start the live session."));
        } finally {
            setBusy(false);
        }
    }

    async function handleEnd() {
        if (!session || !window.confirm(`End the live session for Session ${session.sessionNumber}? Its notes stay in the session log.`)) {
            return;
        }
        setBusy(true);
        try {
            await endLiveSession(campaignId);
            setReloadKey(key => key + 1);
        } catch (err) {
            setActionError(getErrorMessage(err, "Could not end the live session."));
        } finally {
            setBusy(false);
        }
    }

    if (loadError) {
        return (
            <div>
                <h1 className="text-xl font-semibold text-zinc-900 dark:text-zinc-100">{loadError}</h1>
                <Link to="/campaigns" className="mt-4 inline-block text-sm text-zinc-500 hover:text-zinc-900 dark:hover:text-zinc-100">
                    Return to campaigns
                </Link>
            </div>
        );
    }

    if (!campaign || !state) {
        return <div className="text-zinc-500">Loading live session...</div>;
    }

    const status = CONNECTION_LABELS[connection];

    if (!session) {
        return (
            <div className="mx-auto max-w-xl">
                <Link to={`/campaigns/${campaignId}`} className="text-sm text-zinc-500 hover:text-zinc-900 dark:hover:text-zinc-100">
                    ← {campaign.name}
                </Link>
                <section className="mt-4 rounded-xl border border-zinc-200 p-8 text-center dark:border-zinc-800">
                    <Radio className="mx-auto text-zinc-400" />
                    <h2 className="mt-2 text-lg font-semibold text-zinc-900 dark:text-zinc-100">No live session is running</h2>
                    {isGm ? (
                        <>
                            <p className="mt-1 text-sm text-zinc-500">
                                Start one for the next session, or pick an entry with <span className="font-medium">Play live</span> in
                                the campaign's session log.
                            </p>
                            <button
                                onClick={handleStart}
                                disabled={busy}
                                className="mt-4 rounded-md bg-indigo-600 px-4 py-2 text-white hover:bg-indigo-500 disabled:opacity-50"
                            >
                                {busy ? "Starting..." : "Start the next session"}
                            </button>
                        </>
                    ) : (
                        <p className="mt-1 text-sm text-zinc-500">This page updates by itself when your GM starts one.</p>
                    )}
                    {actionError && <p className="mt-3 text-sm text-red-500">{actionError}</p>}
                    <p className="mt-4 flex items-center justify-center gap-1.5 text-xs text-zinc-500" role="status">
                        <span className={`h-2 w-2 rounded-full ${status.dot}`} /> {status.label}
                    </p>
                </section>
            </div>
        );
    }

    const viewedId = viewedMap?.id ?? null;

    return (
        // Fill the whole content area: cancel the layout's padding and stop the page from scrolling.
        <div className="-m-6 flex h-[calc(100vh-4rem)] flex-col overflow-hidden">

            <div className="flex flex-wrap items-center gap-x-3 gap-y-2 border-b border-zinc-200 bg-white px-3 py-2 dark:border-zinc-800 dark:bg-zinc-950">
                <button
                    type="button"
                    onClick={() => setPanelCollapsed(collapsed => !collapsed)}
                    aria-label="Party panel ( [ )"
                    title="Party panel ( [ )"
                    className={`${toolButton} md:hidden`}
                >
                    <Users size={16} />
                </button>
                <Link to={`/campaigns/${campaignId}`} className="text-sm text-zinc-500 hover:text-zinc-900 dark:hover:text-zinc-100" title={campaign.name}>
                    ←<span className="hidden sm:inline"> {campaign.name}</span>
                </Link>
                <div className="min-w-0">
                    <p className="truncate text-sm font-semibold text-zinc-900 dark:text-zinc-100">
                        <span className="text-indigo-600 dark:text-indigo-400">Session {session.sessionNumber}:</span> {session.sessionTitle}
                    </p>
                </div>
                <span className="flex items-center gap-1.5 text-xs text-zinc-500" role="status">
                    <span className={`h-2 w-2 rounded-full ${status.dot}`} />
                    {status.label}
                </span>

                <div className="ml-auto flex flex-wrap items-center gap-2">
                    {isGm && (
                        <MapPicker
                            campaignId={campaignId}
                            maps={maps}
                            viewedId={viewedId}
                            activeId={activeMap?.id ?? null}
                            busy={busy}
                            onView={mapId => setPreview(mapId === (activeMap?.id ?? null) ? undefined : mapId)}
                            onShow={mapId => void handleShowMap(mapId)}
                        />
                    )}
                    {viewedMap && (
                        <div className="flex gap-1">
                            <button type="button" onClick={() => viewer.current?.zoomBy(0.8)} aria-label="Zoom out ( - )" title="Zoom out ( - )" className={toolButton}>
                                <Minus size={16} />
                            </button>
                            <button type="button" onClick={() => viewer.current?.zoomBy(1.25)} aria-label="Zoom in ( + )" title="Zoom in ( + )" className={toolButton}>
                                <Plus size={16} />
                            </button>
                            <button type="button" onClick={() => viewer.current?.fit()} aria-label="Zoom to fit ( F )" title="Zoom to fit ( F )" className={toolButton}>
                                <Maximize size={16} />
                            </button>
                        </div>
                    )}
                    {isGm && (
                        <button
                            onClick={handleEnd}
                            disabled={busy}
                            className="flex items-center gap-1 rounded-md bg-red-600 px-2.5 py-1 text-sm text-white hover:bg-red-500 disabled:opacity-50"
                        >
                            <Square size={13} /> End<span className="hidden sm:inline"> session</span>
                        </button>
                    )}
                </div>
                {actionError && <p className="w-full text-sm text-red-500">{actionError}</p>}
            </div>

            <div className="relative flex min-h-0 flex-1">

                {/* On phones the open panel floats over the map as a drawer. */}
                <div className={panelCollapsed ? "hidden md:block" : "absolute inset-y-0 left-0 z-30 shadow-2xl md:static md:shadow-none"}>
                    <TablePanel
                        characters={characters}
                        npcs={npcs}
                        isGm={isGm}
                        myUsername={user?.username}
                        collapsed={panelCollapsed}
                        onCollapsedChange={setPanelCollapsed}
                    />
                </div>

                <div className="relative min-w-0 flex-1 bg-zinc-200 dark:bg-zinc-900">
                    {isGm && preview !== undefined && (
                        <div className="absolute left-1/2 top-2 z-10 -translate-x-1/2 rounded-full bg-amber-400 px-3 py-1 text-xs font-medium text-amber-950 shadow">
                            Preview: only you see this. Players see {activeMap ? activeMap.name : "no map"}.
                        </div>
                    )}

                    {viewedMap && image ? (
                        <MapViewer
                            // A fresh viewer per map, so each opens fitted.
                            key={viewedMap.id}
                            ref={viewer}
                            image={image}
                            width={viewedMap.width}
                            height={viewedMap.height}
                            name={viewedMap.name}
                        />
                    ) : (
                        <div className="flex h-full flex-col items-center justify-center gap-2 p-6 text-center text-sm text-zinc-500">
                            <MapIcon size={28} className="text-zinc-400" />
                            {isGm
                                ? maps.length > 0
                                    ? "No map is shown. Pick one at the top, then Show to players."
                                    : <span>No maps yet. Upload some in the <Link to={`/campaigns/${campaignId}`} className="underline">campaign's Maps panel</Link>.</span>
                                : "Your GM hasn't shown a map yet."}
                        </div>
                    )}

                    <ChatDock
                        campaignId={campaignId}
                        messages={messages}
                        myUsername={user?.username}
                        isGm={isGm}
                        speakers={speakers}
                        onSend={send}
                        open={chatOpen}
                        onOpenChange={openChat}
                        unread={unread}
                    />
                </div>
            </div>
        </div>
    );
}
