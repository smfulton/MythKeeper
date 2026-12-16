import { useCallback, useEffect, useRef, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { Map as MapIcon, Maximize, MessageSquare, Minus, Play, Plus, Radio, ScanEye, Square, Undo2, Users } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import { useAuth } from "../../../../contexts/AuthContext";
import { usePageTitle } from "../../../../contexts/PageTitleContext";
import { getCharacters } from "../../characters/services/characterApi";
import type { PlayerCharacterResponse } from "../../characters/types/character";
import { useMapImage } from "../../maps/hooks/useMapImage";
import { getMaps } from "../../maps/services/mapApi";
import type { CampaignMapResponse } from "../../maps/types/map";
import { TOKEN_DRAG_TYPE, type MapTokenResponse, type TokenDragData, type TokenMove, type UpdateTokenRequest } from "../../maps/tokens/token";
import { addTokens, getTokens, moveTokens, removeToken, restoreToken, updateToken } from "../../maps/tokens/tokenApi";
import { getNpcs } from "../../npcs/services/npcApi";
import type { NpcResponse } from "../../npcs/types/npc";
import { getCampaign } from "../../services/campaignService";
import { canManageCampaign, type CampaignResponse } from "../../types/campaign";

import ChatDock from "../components/table/ChatDock";
import MapPicker from "../components/table/MapPicker";
import MapViewer, { type MapBox, type MapViewerHandle } from "../components/table/MapViewer";
import PingLayer from "../components/table/PingLayer";
import TablePanel from "../components/table/TablePanel";
import TokenLayer from "../components/table/TokenLayer";
import { useLiveSocket, type LiveConnection } from "../hooks/useLiveSocket";
import { endLiveSession, getLiveState, getSpeakers, ping, postLiveMessage, shareView, showMap, startLiveSession } from "../services/liveApi";
import { useStoredFlag } from "../utils/storage";
import type {
    LiveEvent,
    LiveMapResponse,
    LivePing,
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

const KIND_ORDER = { PC: 0, NPC: 1, ENEMY: 2 } as const;

/** Adds or replaces tokens; an older copy (lower version) never overwrites a newer one. */
function upsert(existing: MapTokenResponse[], incoming: MapTokenResponse[]): MapTokenResponse[] {
    const byId = new Map(existing.map(token => [token.id, token]));
    for (const token of incoming) {
        const current = byId.get(token.id);
        if (!current || token.version >= current.version) {
            byId.set(token.id, token);
        }
    }
    return [...byId.values()].sort((a, b) => KIND_ORDER[a.kind] - KIND_ORDER[b.kind] || a.number - b.number);
}

/** Keys typed into a box, a list or a button's own handling are not shortcuts. */
function isTyping(target: EventTarget | null): boolean {
    return target instanceof HTMLElement
        && (target.isContentEditable || ["INPUT", "TEXTAREA", "SELECT"].includes(target.tagName));
}

/** What Ctrl+Z puts back: tokens' earlier places, or removed tokens. */
type UndoStep =
    | { kind: "move"; mapId: number; before: TokenMove[] }
    | { kind: "remove"; mapId: number; tokens: MapTokenResponse[] };

const UNDO_LIMIT = 20;

/** How long a ping stays on screen (its animation is a little shorter). */
const PING_MS = 2_500;

const CONNECTION_LABELS: Record<LiveConnection, { label: string; dot: string }> = {
    connecting: { label: "Connecting…", dot: "bg-amber-400" },
    connected: { label: "Live", dot: "bg-emerald-500" },
    disconnected: { label: "Reconnecting…", dot: "bg-red-500" }
};

const toolButton = `
    rounded-md border border-zinc-300 p-1.5 text-zinc-600 hover:bg-zinc-100 hover:text-zinc-900 disabled:opacity-40
    dark:border-zinc-700 dark:text-zinc-400 dark:hover:bg-zinc-800 dark:hover:text-zinc-100
`;

/**
 * The tabletop: a top bar, the party on the left, the shared map with tokens in the middle and
 * chat with dice in the bottom-right corner. The GM can open it between sessions to set maps and
 * tokens up. Shortcuts: F fit, + / - zoom, C chat, [ party panel, arrows move the selection,
 * Tab next token, Esc deselect, Delete remove (GM), Ctrl+Z undo (GM). Hold still on the map to ping;
 * the GM's L ("look here") moves everyone's view to theirs.
 */
export default function LiveSessionPage() {

    const { id } = useParams();
    const campaignId = Number(id);
    const { user } = useAuth();
    const myUsername = user?.username;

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

    /** The tokens of the map on screen, tagged with that map so a switch never shows stale ones. */
    const [tokenState, setTokenState] = useState<{ mapId: number; tokens: MapTokenResponse[] } | null>(null);
    const [tokenReload, setTokenReload] = useState(0);
    const [selected, setSelected] = useState<Set<number>>(new Set());
    const [pulse, setPulse] = useState<{ id: number; key: number } | null>(null);
    const [undoCount, setUndoCount] = useState(0);
    const undoStack = useRef<UndoStep[]>([]);

    const [panelCollapsed, setPanelCollapsed] = useStoredFlag("mk.live.panelCollapsed", window.innerWidth < 768);
    const [chatOpen, setChatOpen] = useStoredFlag("mk.live.chatOpen", true);
    /** The newest message id seen before the chat was closed, for the unread count. */
    const [seenId, setSeenId] = useState(0);

    const viewer = useRef<MapViewerHandle>(null);

    const [pings, setPings] = useState<LivePing[]>([]);
    const pingKey = useRef(0);
    const lastPing = useRef(0);
    /** "Gwen moved your view", shown for a moment. */
    const [viewNotice, setViewNotice] = useState("");
    const noticeTimer = useRef<number | undefined>(undefined);
    useEffect(() => () => window.clearTimeout(noticeTimer.current), []);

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
    const viewedId = viewedMap?.id ?? null;
    const image = useMapImage(campaignId, viewedId);

    // Load the tokens of the map on screen (again after a reconnect).
    useEffect(() => {
        if (viewedId == null) {
            return;
        }
        let cancelled = false;
        getTokens(campaignId, viewedId)
            .then(tokens => {
                if (!cancelled) {
                    setTokenState({ mapId: viewedId, tokens });
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setActionError(getErrorMessage(err, "Could not load the tokens."));
                }
            });
        return () => {
            cancelled = true;
        };
    }, [campaignId, viewedId, tokenReload, reloadKey]);

    const tokens = viewedId != null && tokenState?.mapId === viewedId ? tokenState.tokens : null;
    // The socket handler is created per render, but events can arrive between renders.
    const viewedIdRef = useRef(viewedId);
    useEffect(() => {
        viewedIdRef.current = viewedId;
    }, [viewedId]);
    const canShareView = isGm && !!session && !!activeMap && viewedId === activeMap.id;
    const visiblePings = pings.filter(p => p.mapId === viewedId);
    const visibleSelection = new Set((tokens ?? []).filter(token => selected.has(token.id)).map(token => token.id));

    function applyTokens(mapId: number, change: (tokens: MapTokenResponse[]) => MapTokenResponse[]) {
        setTokenState(current => current && current.mapId === mapId ? { mapId, tokens: change(current.tokens) } : current);
    }

    function handleEvent(event: LiveEvent) {
        if (event.type === "MESSAGE" && event.message) {
            const message = event.message;
            setState(current => current?.session?.id === message.liveSessionId
                ? { ...current, messages: merge(current.messages, [message]) }
                : current);
        } else if (event.type === "MAP_CHANGED" && event.session) {
            const changed = event.session;
            setState(current => current?.session?.id === changed.id ? { ...current, session: changed } : current);
            // A GM previewing the map that is now shown goes back to following the table.
            setPreview(current => (current === (changed.activeMap?.id ?? null) ? undefined : current));
        } else if (event.type === "PING" && event.signal) {
            const shown: LivePing = { ...event.signal, key: ++pingKey.current };
            setPings(current => [...current.slice(-19), shown]);
            window.setTimeout(() => setPings(current => current.filter(p => p.key !== shown.key)), PING_MS);
        } else if (event.type === "VIEW" && event.signal) {
            followView(event.signal.mapId, event.signal.x, event.signal.y, event.signal.zoom ?? 1, event.signal.username, event.signal.name);
        } else if (event.type === "TOKEN_REMOVED" && event.mapId != null) {
            const gone = new Set(event.removedTokenIds ?? []);
            applyTokens(event.mapId, list => list.filter(token => !gone.has(token.id)));
        } else if (event.type.startsWith("TOKEN_") && event.mapId != null) {
            applyTokens(event.mapId, list => upsert(list, event.tokens ?? []));
        } else {
            // Started or ended: reload to pick up the new state.
            setReloadKey(key => key + 1);
        }
    }

    // Reload on every (re)connect, to catch anything missed while offline.
    const connection = useLiveSocket(campaignId, handleEvent, () => setReloadKey(key => key + 1));

    /** Follows the GM's "look here", when it's for the map on this screen and from someone else. */
    function followView(mapId: number, x: number, y: number, zoom: number, username: string, name: string) {
        if (mapId !== viewedIdRef.current || username === myUsername) {
            return;
        }
        viewer.current?.goTo(x, y, zoom);
        setViewNotice(`${name} moved your view`);
        window.clearTimeout(noticeTimer.current);
        noticeTimer.current = window.setTimeout(() => setViewNotice(""), 2_500);
    }

    async function handlePing(fx: number, fy: number) {
        const now = Date.now();
        if (viewedId == null || now - lastPing.current < 300) {
            return;
        }
        lastPing.current = now;
        try {
            await ping(campaignId, viewedId, fx, fy);
        } catch (err) {
            fail(err, "Could not ping.");
        }
    }

    async function handleShareView() {
        const current = viewer.current?.getView();
        if (!current || !activeMap || viewedId !== activeMap.id) {
            return;
        }
        try {
            await shareView(campaignId, activeMap.id, current.fx, current.fy, current.zoom);
            setViewNotice("Everyone now sees what you see");
            window.clearTimeout(noticeTimer.current);
            noticeTimer.current = window.setTimeout(() => setViewNotice(""), 2_000);
        } catch (err) {
            fail(err, "Could not move everyone's view.");
        }
    }

    function openChat(open: boolean) {
        if (!open) {
            setSeenId(lastId);
        }
        setChatOpen(open);
    }

    const canMove = useCallback((token: MapTokenResponse) => {
        if (token.locked) {
            return false;
        }
        return isGm || (token.ownerUsername === myUsername && !token.hidden && !!session);
    }, [isGm, myUsername, session]);

    function fail(err: unknown, fallback: string) {
        setActionError(getErrorMessage(err, fallback));
    }

    function pushUndo(step: UndoStep) {
        undoStack.current = [...undoStack.current, step].slice(-UNDO_LIMIT);
        setUndoCount(undoStack.current.length);
    }

    // --- Token actions ---

    async function handleMoveEnd(moves: TokenMove[], recordUndo = true) {
        if (viewedId == null || !tokens || moves.length === 0) {
            return;
        }
        const mapId = viewedId;
        const before = tokens.filter(token => moves.some(move => move.id === token.id)).map(token => ({ id: token.id, x: token.x, y: token.y }));
        // Show the new places at once; the server's answer (and its event) confirm them.
        applyTokens(mapId, list => list.map(token => {
            const move = moves.find(candidate => candidate.id === token.id);
            return move ? { ...token, x: move.x, y: move.y } : token;
        }));
        setActionError("");
        try {
            const saved = await moveTokens(campaignId, mapId, moves);
            applyTokens(mapId, list => upsert(list, saved));
            if (isGm && recordUndo) {
                pushUndo({ kind: "move", mapId, before });
            }
        } catch (err) {
            fail(err, "Could not move that.");
            setTokenReload(key => key + 1);
        }
    }

    async function handlePlace(data: TokenDragData, at?: { fx: number; fy: number }) {
        if (viewedId == null) {
            return;
        }
        const mapId = viewedId;
        const point = at ?? viewer.current?.screenCenter() ?? { fx: 0.5, fy: 0.5 };
        setActionError("");
        try {
            const added = await addTokens(campaignId, mapId, { kind: data.kind, characterId: data.characterId, npcId: data.npcId, x: point.fx, y: point.fy });
            applyTokens(mapId, list => upsert(list, added));
            setSelected(new Set(added.map(token => token.id)));
        } catch (err) {
            fail(err, "Could not place that.");
        }
    }

    async function handleAddEnemies(name: string, count: number, maxHp: number | null, hidden: boolean): Promise<string | null> {
        if (viewedId == null) {
            return "Pick a map first.";
        }
        const mapId = viewedId;
        const point = viewer.current?.screenCenter() ?? { fx: 0.5, fy: 0.5 };
        try {
            const added = await addTokens(campaignId, mapId, {
                kind: "ENEMY", name, count, x: point.fx, y: point.fy, maxHp: maxHp ?? undefined, hidden
            });
            applyTokens(mapId, list => upsert(list, added));
            setSelected(new Set(added.map(token => token.id)));
            return null;
        } catch (err) {
            return getErrorMessage(err, "Could not add the enemies.");
        }
    }

    async function handleUpdate(tokenId: number, request: UpdateTokenRequest) {
        if (viewedId == null) {
            return;
        }
        const mapId = viewedId;
        setActionError("");
        try {
            const saved = await updateToken(campaignId, mapId, tokenId, request);
            applyTokens(mapId, list => upsert(list, [saved]));
        } catch (err) {
            fail(err, "Could not change that token.");
        }
    }

    async function handleRemove(ids: number[]) {
        if (viewedId == null || !tokens || !isGm || ids.length === 0) {
            return;
        }
        const mapId = viewedId;
        const removed = tokens.filter(token => ids.includes(token.id));
        applyTokens(mapId, list => list.filter(token => !ids.includes(token.id)));
        setSelected(new Set());
        setActionError("");
        const done: MapTokenResponse[] = [];
        for (const token of removed) {
            try {
                await removeToken(campaignId, mapId, token.id);
                done.push(token);
            } catch (err) {
                fail(err, "Could not remove that token.");
                setTokenReload(key => key + 1);
            }
        }
        if (done.length > 0) {
            pushUndo({ kind: "remove", mapId, tokens: done });
        }
    }

    async function handleUndo() {
        const step = undoStack.current.pop();
        setUndoCount(undoStack.current.length);
        if (!step) {
            return;
        }
        setActionError("");
        try {
            if (step.kind === "move") {
                const saved = await moveTokens(campaignId, step.mapId, step.before);
                applyTokens(step.mapId, list => upsert(list, saved));
            } else {
                for (const token of step.tokens) {
                    const back = await restoreToken(campaignId, step.mapId, token);
                    applyTokens(step.mapId, list => upsert(list, [back]));
                }
            }
        } catch (err) {
            fail(err, "Could not undo that.");
            setTokenReload(key => key + 1);
        }
    }

    function pick(tokenId: number) {
        const token = tokens?.find(candidate => candidate.id === tokenId);
        if (!token) {
            return;
        }
        setSelected(new Set([tokenId]));
        viewer.current?.centerOn(token.x, token.y);
        setPulse(current => ({ id: tokenId, key: (current?.key ?? 0) + 1 }));
    }

    function handleSelect(tokenId: number, additive: boolean) {
        setSelected(current => {
            if (!additive) {
                return new Set([tokenId]);
            }
            const next = new Set(current);
            if (next.has(tokenId)) {
                next.delete(tokenId);
            } else {
                next.add(tokenId);
            }
            return next;
        });
    }

    function handleBoxSelect(box: MapBox, additive: boolean) {
        const inside = (tokens ?? []).filter(token => token.x >= box.x1 && token.x <= box.x2 && token.y >= box.y1 && token.y <= box.y2);
        setSelected(current => new Set([...(additive ? current : []), ...inside.map(token => token.id)]));
    }

    function handleDrop(data: string, fx: number, fy: number) {
        try {
            const parsed = JSON.parse(data) as TokenDragData;
            void handlePlace(parsed, { fx: Math.min(1, Math.max(0, fx)), fy: Math.min(1, Math.max(0, fy)) });
        } catch {
            // Not ours.
        }
    }

    // Keyboard shortcuts. Kept in a ref so the listener is added once and always sees fresh state.
    const shortcuts = useRef<(event: KeyboardEvent) => void>(() => {});
    useEffect(() => {
        shortcuts.current = (event: KeyboardEvent) => {
            if (isTyping(event.target) || event.altKey) {
                return;
            }
            const key = event.key.toLowerCase();
            if ((event.ctrlKey || event.metaKey) && key === "z") {
                if (isGm) {
                    event.preventDefault();
                    void handleUndo();
                }
                return;
            }
            if (event.ctrlKey || event.metaKey) {
                return;
            }
            const list = tokens ?? [];
            const chosen = list.filter(token => visibleSelection.has(token.id));

            if (key === "f") {
                viewer.current?.fit();
            } else if (key === "+" || key === "=") {
                viewer.current?.zoomBy(1.25);
            } else if (key === "-" || key === "_") {
                viewer.current?.zoomBy(0.8);
            } else if (key === "c" && session) {
                openChat(!chatOpen);
            } else if (key === "l" && canShareView) {
                void handleShareView();
            } else if (key === "[") {
                setPanelCollapsed(collapsed => !collapsed);
            } else if (key === "escape") {
                setSelected(new Set());
            } else if (key === "tab" && list.length > 0) {
                const index = chosen.length > 0 ? list.findIndex(token => token.id === chosen[chosen.length - 1].id) : -1;
                const step = event.shiftKey ? -1 : 1;
                pick(list[(index + step + list.length) % list.length].id);
            } else if ((key === "delete" || key === "backspace") && isGm && chosen.length > 0) {
                void handleRemove(chosen.map(token => token.id));
            } else if (key.startsWith("arrow") && chosen.length > 0) {
                const step = event.shiftKey ? 0.025 : 0.005;
                const dx = key === "arrowleft" ? -step : key === "arrowright" ? step : 0;
                const dy = key === "arrowup" ? -step : key === "arrowdown" ? step : 0;
                const moves = chosen.filter(canMove).map(token => ({
                    id: token.id,
                    x: Math.min(1, Math.max(0, token.x + dx)),
                    y: Math.min(1, Math.max(0, token.y + dy)),
                    version: token.version
                }));
                void handleMoveEnd(moves);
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
            fail(err, "Could not show that map.");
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
            fail(err, "Could not start the live session.");
        } finally {
            setBusy(false);
        }
    }

    async function handleEnd() {
        if (!session || !window.confirm(`End the live session for Session ${session.sessionNumber}? Its notes stay in the session log, and tokens stay on their maps.`)) {
            return;
        }
        setBusy(true);
        try {
            await endLiveSession(campaignId);
            setReloadKey(key => key + 1);
        } catch (err) {
            fail(err, "Could not end the live session.");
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

    // Players wait for the GM; the GM can always open the table to set things up.
    if (!session && !isGm) {
        return (
            <div className="mx-auto max-w-xl">
                <Link to={`/campaigns/${campaignId}`} className="text-sm text-zinc-500 hover:text-zinc-900 dark:hover:text-zinc-100">
                    ← {campaign.name}
                </Link>
                <section className="mt-4 rounded-xl border border-zinc-200 p-8 text-center dark:border-zinc-800">
                    <Radio className="mx-auto text-zinc-400" />
                    <h2 className="mt-2 text-lg font-semibold text-zinc-900 dark:text-zinc-100">No live session is running</h2>
                    <p className="mt-1 text-sm text-zinc-500">This page updates by itself when your GM starts one.</p>
                    <p className="mt-4 flex items-center justify-center gap-1.5 text-xs text-zinc-500" role="status">
                        <span className={`h-2 w-2 rounded-full ${status.dot}`} /> {status.label}
                    </p>
                </section>
            </div>
        );
    }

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
                    {session ? (
                        <p className="truncate text-sm font-semibold text-zinc-900 dark:text-zinc-100">
                            <span className="text-indigo-600 dark:text-indigo-400">Session {session.sessionNumber}:</span> {session.sessionTitle}
                        </p>
                    ) : (
                        <p className="truncate text-sm font-semibold text-zinc-900 dark:text-zinc-100">
                            Table setup <span className="font-normal text-zinc-500">· not live</span>
                        </p>
                    )}
                </div>
                {session && (
                    <span className="flex items-center gap-1.5 text-xs text-zinc-500" role="status">
                        <span className={`h-2 w-2 rounded-full ${status.dot}`} />
                        {status.label}
                    </span>
                )}

                <div className="ml-auto flex flex-wrap items-center gap-2">
                    {isGm && (
                        <MapPicker
                            campaignId={campaignId}
                            maps={maps}
                            viewedId={viewedId}
                            activeId={activeMap?.id ?? null}
                            busy={busy}
                            canShow={!!session}
                            onView={mapId => setPreview(session && mapId === (activeMap?.id ?? null) ? undefined : mapId)}
                            onShow={mapId => void handleShowMap(mapId)}
                        />
                    )}
                    {viewedMap && (
                        <div className="flex gap-1">
                            {isGm && (
                                <button type="button" onClick={() => void handleUndo()} disabled={undoCount === 0} aria-label="Undo ( Ctrl+Z )" title="Undo the last move or removal ( Ctrl+Z )" className={toolButton}>
                                    <Undo2 size={16} />
                                </button>
                            )}
                            {canShareView && (
                                <button
                                    type="button"
                                    onClick={() => void handleShareView()}
                                    aria-label="Look here: move everyone's view to yours ( L )"
                                    title="Look here: move everyone's view to yours ( L )"
                                    className={toolButton}
                                >
                                    <ScanEye size={16} />
                                </button>
                            )}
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
                    {isGm && (session ? (
                        <button
                            onClick={handleEnd}
                            disabled={busy}
                            className="flex items-center gap-1 rounded-md bg-red-600 px-2.5 py-1 text-sm text-white hover:bg-red-500 disabled:opacity-50"
                        >
                            <Square size={13} /> End<span className="hidden sm:inline"> session</span>
                        </button>
                    ) : (
                        <button
                            onClick={handleStart}
                            disabled={busy}
                            className="flex items-center gap-1 rounded-md bg-indigo-600 px-2.5 py-1 text-sm text-white hover:bg-indigo-500 disabled:opacity-50"
                        >
                            <Play size={13} /> {busy ? "Starting…" : "Start session"}
                        </button>
                    ))}
                </div>
                {actionError && (
                    <p className="w-full text-sm text-red-500" role="alert">
                        {actionError}
                        <button type="button" onClick={() => setActionError("")} className="ml-2 text-xs underline">dismiss</button>
                    </p>
                )}
            </div>

            <div className="relative flex min-h-0 flex-1">

                {/* On phones the open panel floats over the map as a drawer. */}
                <div className={panelCollapsed ? "hidden md:block" : "absolute inset-y-0 left-0 z-30 shadow-2xl md:static md:shadow-none"}>
                    <TablePanel
                        characters={characters}
                        npcs={npcs}
                        tokens={viewedMap ? tokens ?? [] : null}
                        isGm={isGm}
                        myUsername={myUsername}
                        collapsed={panelCollapsed}
                        onCollapsedChange={setPanelCollapsed}
                        selected={visibleSelection}
                        onPick={pick}
                        onPlace={data => void handlePlace(data)}
                        onAddEnemies={handleAddEnemies}
                        onUpdate={(tokenId, request) => void handleUpdate(tokenId, request)}
                        onRemove={tokenId => void handleRemove([tokenId])}
                    />
                </div>

                <div className="relative min-w-0 flex-1 bg-zinc-200 dark:bg-zinc-900">
                    {isGm && viewedMap && (!session || preview !== undefined) && (
                        <div className="absolute left-1/2 top-2 z-10 -translate-x-1/2 rounded-full bg-amber-400 px-3 py-1 text-xs font-medium text-amber-950 shadow">
                            {session
                                ? `Preview: only you see this. Players see ${activeMap ? activeMap.name : "no map"}.`
                                : "Not live: only GMs see this. Set tokens up, then start the session."}
                        </div>
                    )}

                    {viewNotice && (
                        <div className="pointer-events-none absolute left-1/2 top-10 z-10 -translate-x-1/2 rounded-full bg-indigo-600 px-3 py-1 text-xs font-medium text-white shadow" role="status">
                            {viewNotice}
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
                            onBackgroundClick={() => setSelected(new Set())}
                            onBoxSelect={handleBoxSelect}
                            onDropData={isGm ? handleDrop : undefined}
                            onLongPress={session || isGm ? (fx, fy) => void handlePing(fx, fy) : undefined}
                            dropType={TOKEN_DRAG_TYPE}
                            overlay={scale => tokens && (
                                <>
                                <TokenLayer
                                    tokens={tokens}
                                    width={viewedMap.width}
                                    height={viewedMap.height}
                                    scale={scale}
                                    selected={visibleSelection}
                                    canMove={canMove}
                                    onSelect={handleSelect}
                                    onMoveEnd={moves => void handleMoveEnd(moves)}
                                    pulse={pulse}
                                />
                                <PingLayer pings={visiblePings} width={viewedMap.width} height={viewedMap.height} scale={scale} />
                                </>
                            )}
                        />
                    ) : (
                        <div className="flex h-full flex-col items-center justify-center gap-2 p-6 text-center text-sm text-zinc-500">
                            <MapIcon size={28} className="text-zinc-400" />
                            {isGm
                                ? maps.length > 0
                                    ? session ? "No map is shown. Pick one at the top, then Show to players." : "Pick a map at the top to set it up."
                                    : <span>No maps yet. Upload some in the <Link to={`/campaigns/${campaignId}`} className="underline">campaign's Maps panel</Link>.</span>
                                : "Your GM hasn't shown a map yet."}
                        </div>
                    )}

                    {session ? (
                        <ChatDock
                            campaignId={campaignId}
                            messages={messages}
                            myUsername={myUsername}
                            isGm={isGm}
                            speakers={speakers}
                            onSend={send}
                            open={chatOpen}
                            onOpenChange={openChat}
                            unread={unread}
                        />
                    ) : (
                        <p className="absolute bottom-3 right-3 z-20 flex items-center gap-2 rounded-full border border-zinc-200 bg-white px-4 py-2 text-sm text-zinc-500 shadow-lg dark:border-zinc-700 dark:bg-zinc-900">
                            <MessageSquare size={16} /> Chat opens when the session starts
                        </p>
                    )}
                </div>
            </div>
        </div>
    );
}
