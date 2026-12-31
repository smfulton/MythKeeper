import { useCallback, useEffect, useRef, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { Box, Captions, CaptionsOff, Circle, Cloud, CloudFog, Cone, FileText, Grid3x3, Group as GroupIcon, Map as MapIcon, Maximize, MessageSquare, Minus, Pencil, Play, Plus, Radio, Ruler, ScanEye, Slash, Square, Undo2, Users } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import { useAuth } from "../../../../contexts/AuthContext";
import { useShowInMenu } from "../../../../contexts/CampaignMenuContext";
import { usePageTitle } from "../../../../contexts/PageTitleContext";
import { getCharacters } from "../../characters/services/characterApi";
import { getParty, playSheet } from "../../characters/sheet/services/sheetApi";
import type { PartyMember } from "../../characters/sheet/types/party";
import type { SheetPlayAction } from "../../characters/sheet/types/sheet";
import type { PlayerCharacterResponse } from "../../characters/types/character";
import TableHandouts from "../../handouts/components/TableHandouts";
import { useMapImage } from "../../maps/hooks/useMapImage";
import { fillMapFog, getMaps, paintMapFog, setMapFog, setMapGrid } from "../../maps/services/mapApi";
import type { CampaignMapResponse, MapFog, MapGrid } from "../../maps/types/map";
import type { DrawSettings } from "../../maps/drawings/drawing";
import { firstColor } from "../../maps/drawings/drawings";
import { useMapDrawings } from "../../maps/drawings/useMapDrawings";
import { TOKEN_DRAG_TYPE, type CombatResponse, type MapTokenResponse, type BulkTokenRequest, type PlateMode, type TokenDragData, type TokenMove, type UpdateTokenGroupRequest, type UpdateTokenRequest } from "../../maps/tokens/token";
import { addTokens, bulkTokens, getTokens, groupTokens, moveTokens, removeToken, restoreToken, ungroupTokens, updateToken, updateTokenGroup } from "../../maps/tokens/tokenApi";
import { endCombat, getCombat, nextTurn, previousTurn, rollInitiative, startCombat } from "../../maps/tokens/combatApi";
import { getNpcs } from "../../npcs/services/npcApi";
import type { NpcResponse } from "../../npcs/types/npc";
import { setCharacterPicture, setEnemyPicture, setNpcPicture, tokenPicture } from "../../pictures/pictureApi";
import TableLoot from "../../loot/components/TableLoot";
import TableSafety from "../../safety/components/TableSafety";
import XCardNotice from "../../safety/components/XCardNotice";
import TableScreenButton from "../../screen/components/TableScreenButton";
import { useTableScreen } from "../../screen/hooks/useTableScreen";
import { showOnScreen } from "../../screen/services/tableScreenApi";
import { getCampaign } from "../../services/campaignService";
import { canManageCampaign, type CampaignResponse } from "../../types/campaign";

import ChatDock from "../components/table/ChatDock";
import DrawLayer from "../components/table/DrawLayer";
import DrawPanel from "../components/table/DrawPanel";
import FitLayer from "../components/table/FitLayer";
import GridLayer from "../components/table/GridLayer";
import GridPanel from "../components/table/GridPanel";
import InitiativePanel from "../components/table/InitiativePanel";
import MapPicker from "../components/table/MapPicker";
import MapViewer, { type MapBox, type MapViewerHandle } from "../components/table/MapViewer";
import MeasureLayer from "../components/table/MeasureLayer";
import PingLayer from "../components/table/PingLayer";
import FogLayer from "../components/table/FogLayer";
import FogPaintLayer from "../components/table/FogPaintLayer";
import FogPanel, { type FogTool } from "../components/table/FogPanel";
import SheetPanel from "../components/table/SheetPanel";
import TablePanel from "../components/table/TablePanel";
import TokenLayer from "../components/table/TokenLayer";
import SelectionBar from "../components/table/SelectionBar";
import type { EnemyAdd } from "../components/table/TablePanel";
import { useLiveSocket, type LiveConnection } from "../hooks/useLiveSocket";
import { endLiveSession, getLiveState, getSpeakers, ping, postLiveMessage, shareMeasure, shareView, showMap, startLiveSession } from "../services/liveApi";
import { stored, useStoredFlag } from "../utils/storage";
import { useCurrentSlug } from "../../hooks/useCurrentSlug";
import { campaignPath, sectionPath, sheetPath } from "../../utils/campaignPaths";
import { squaresOf, type CreatureSize } from "../../types/creatureSize";
import { newerFog } from "../utils/fog";
import { gridFromBox, snapCentre, snapResized, type MapPoint } from "../utils/grid";
import { sameTurn } from "../utils/initiative";
import { mergeMessages as merge, nextTokenId, nudge, nudgeOnGrid, placeTokens, toggleSelection, tokensInBox, upsertTokens as upsert } from "../utils/tabletop";
import type {
    LiveEvent,
    LiveMapResponse,
    LiveMeasure,
    LivePing,
    LiveStateResponse,
    MeasureShape,
    SpeakAs,
    SpeakerOption
} from "../types/live";

/** Keys typed into a box, a list or a button's own handling are not shortcuts. */
function isTyping(target: EventTarget | null): boolean {
    return target instanceof HTMLElement
        && (target.isContentEditable || ["INPUT", "TEXTAREA", "SELECT"].includes(target.tagName));
}

/** In a part that uses the keys itself, such as the sheet beside the map: Tab there goes to the next field. */
function hasOwnKeys(target: EventTarget | null): boolean {
    return target instanceof Element && target.closest("[data-own-keys]") !== null;
}

/** What Ctrl+Z puts back: tokens' earlier places, removed tokens, or HP and conditions changed together. */
type UndoStep =
    | { kind: "move"; mapId: string; before: TokenMove[] }
    | { kind: "remove"; mapId: string; tokens: MapTokenResponse[] }
    | { kind: "change"; mapId: string; before: MapTokenResponse[] };

const UNDO_LIMIT = 20;

/** How long a ping stays on screen (its animation is a little shorter). */
const PING_MS = 2_500;

/** How long someone else's measurement stays on screen. */
const MEASURE_MS = 8_000;

const MEASURE_TOOLS: { shape: MeasureShape; label: string; icon: typeof Ruler }[] = [
    { shape: "RULER", label: "Ruler ( M )", icon: Ruler },
    { shape: "CIRCLE", label: "Circle", icon: Circle },
    { shape: "CONE", label: "Cone", icon: Cone },
    { shape: "LINE", label: "Line", icon: Slash },
    { shape: "CUBE", label: "Cube", icon: Box }
];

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
 * Tab next token, Esc deselect, Delete remove (GM), Ctrl+Z undo (GM), Ctrl+G group the selected enemies (GM),
 * Ctrl+Shift+G ungroup them. Hold still on the map to ping;
 * the GM's L ("look here") moves everyone's view to theirs. M takes the ruler (on maps with a grid).
 * D opens the drawing tools; while they are open, E takes the eraser and Ctrl+Z and Ctrl+Y are about my drawings.
 */
/** A new key: names now show always by default, also for those who had the old default saved. */
const PLATES_KEY = "mk.live.nameplates";
/** Color, size and the rest, as this browser had them last. */
const DRAW_KEY = "mk.live.draw";

function storedDrawing(username: string | undefined): DrawSettings {
    const first: DrawSettings = { tool: "PEN", color: firstColor(username ?? ""), size: 1, filled: false, snap: false, gmOnly: false, onlyMine: false };
    try {
        const { color, size, filled, snap } = JSON.parse(localStorage.getItem(DRAW_KEY) ?? "{}") as Partial<DrawSettings>;
        return {
            ...first,
            color: /^#[0-9a-f]{6}$/i.test(color ?? "") ? color! : first.color,
            size: size != null && [0, 1, 2, 3].includes(size) ? size : first.size,
            filled: filled === true,
            snap: snap === true
        };
    } catch {
        return first;
    }
}

const currentTime = () => Date.now();

const PLATE_MODES: PlateMode[] = ["always", "never"];
const PLATE_LABELS: Record<PlateMode, string> = { always: "on", never: "off" };

export default function LiveSessionPage() {

    const { campaignId = "" } = useParams();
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
    /** What the sheets say of the characters this user may change. */
    const [party, setParty] = useState<PartyMember[]>([]);
    const [playing, setPlaying] = useState(false);
    const [characterReload, setCharacterReload] = useState(0);
    const [npcs, setNpcs] = useState<NpcResponse[]>([]);
    const [maps, setMaps] = useState<CampaignMapResponse[]>([]);

    /** GM only: a map previewed on this screen; undefined follows what the players see. */
    const [preview, setPreview] = useState<string | null | undefined>(undefined);

    /** The tokens of the map on screen, tagged with that map so a switch never shows stale ones. */
    const [tokenState, setTokenState] = useState<{ mapId: string; tokens: MapTokenResponse[] } | null>(null);
    /** Whose turn it is on the map on screen (tagged with its map). */
    const [combatState, setCombatState] = useState<CombatResponse | null>(null);
    const [combatBusy, setCombatBusy] = useState(false);
    const [tokenReload, setTokenReload] = useState(0);
    const [selected, setSelected] = useState<Set<string>>(new Set());
    const [pulse, setPulse] = useState<{ id: string; key: number } | null>(null);
    /** The tokens of the panel row under the mouse. */
    const [hovered, setHovered] = useState<Set<string>>(new Set());
    const [plates, setPlates] = useState<PlateMode>(() => stored<PlateMode>(PLATES_KEY, "always", PLATE_MODES));
    useEffect(() => {
        localStorage.setItem(PLATES_KEY, plates);
    }, [plates]);
    const [undoCount, setUndoCount] = useState(0);
    const undoStack = useRef<UndoStep[]>([]);

    const [panelCollapsed, setPanelCollapsed] = useStoredFlag("mk.live.panelCollapsed", window.innerWidth < 768);
    const [chatOpen, setChatOpen] = useStoredFlag("mk.live.chatOpen", true);
    /** Whose sheet is open beside the map, and the one to open next time. */
    const [openSheet, setOpenSheet] = useState<string | null>(null);
    const [lastSheet, setLastSheet] = useState<string | null>(null);
    /** The open sheet has edits that closing it would lose. */
    const sheetUnsaved = useRef(false);
    const setSheetUnsaved = useCallback((unsaved: boolean) => {
        sheetUnsaved.current = unsaved;
    }, []);
    /** The newest message id seen before the chat was closed, for the unread count. */
    const [seenId, setSeenId] = useState<string | null>(null);

    const [handoutsVersion, setHandoutsVersion] = useState(0);
    const [openHandout, setOpenHandout] = useState<string | null>(null);
    const [safetyVersion, setSafetyVersion] = useState(0);
    const [lootVersion, setLootVersion] = useState(0);
    const [screenVersion, setScreenVersion] = useState(0);
    /** GMs: a tap of the X-card that they haven't closed yet. */
    const [xCard, setXCard] = useState<string | null>(null);

    const viewer = useRef<MapViewerHandle>(null);

    const [pings, setPings] = useState<LivePing[]>([]);
    const [measures, setMeasures] = useState<LiveMeasure[]>([]);
    /** The measuring tool in hand; dragging on the map then measures instead of panning. */
    const [tool, setTool] = useState<MeasureShape | null>(null);
    /** GM: the grid being set up, tagged with its map. */
    const [gridDraft, setGridDraft] = useState<{ mapId: string; grid: MapGrid } | null>(null);
    /** GM: the fog tools, open for this map. */
    const [fogPanel, setFogPanel] = useState<string | null>(null);
    const [fogTool, setFogTool] = useState<FogTool>({ shape: "RECTANGLE", reveal: true, radius: 0.04 });
    /** The drawing tools, open for this map. */
    const [drawPanel, setDrawPanel] = useState<string | null>(null);
    const [drawing, setDrawing] = useState(() => storedDrawing(myUsername));
    const [drawingsHidden, setDrawingsHidden] = useState(false);
    const [fitting, setFitting] = useState(false);
    const [fitCount, setFitCount] = useState(3);
    const pingKey = useRef(0);
    const lastPing = useRef(0);
    /** "Gwen moved your view", shown for a moment. */
    const [viewNotice, setViewNotice] = useState("");
    const noticeTimer = useRef<number | undefined>(undefined);
    useEffect(() => () => window.clearTimeout(noticeTimer.current), []);

    useCurrentSlug(campaign?.name);
    useShowInMenu(campaign);
    usePageTitle(campaign ? `${campaign.name} · Live` : undefined);

    useEffect(() => {
        let cancelled = false;

        Promise.all([getCampaign(campaignId), getLiveState(campaignId), getSpeakers(campaignId), getCharacters(campaignId), getNpcs(campaignId), getParty(campaignId)])
            .then(async ([campaignData, liveState, speakerOptions, characterList, npcList, partyList]) => {
                const mapList = canManageCampaign(campaignData.role) ? await getMaps(campaignId) : [];
                if (!cancelled) {
                    setCampaign(campaignData);
                    setState(liveState);
                    setXCard(current => liveState.xCardTap ?? current);
                    setSpeakers(speakerOptions);
                    setCharacters(characterList);
                    setNpcs(npcList);
                    setParty(partyList);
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

    // Someone claimed, released or edited a character, or its sheet: who is in the party, how they are
    // and who I can speak as.
    useEffect(() => {
        if (characterReload === 0) {
            return;
        }
        let cancelled = false;
        Promise.all([getCharacters(campaignId), getSpeakers(campaignId), getParty(campaignId)])
            .then(([characterList, speakerOptions, partyList]) => {
                if (!cancelled) {
                    setParty(partyList);
                    setCharacters(characterList);
                    setSpeakers(speakerOptions);
                }
            })
            .catch(() => {
                // The next change or reconnect loads them again.
            });
        return () => {
            cancelled = true;
        };
    }, [campaignId, characterReload]);

    const isGm = campaign ? canManageCampaign(campaign.role) : false;
    const tableScreen = useTableScreen(campaignId, isGm, screenVersion + reloadKey);
    const session = state?.session ?? null;
    const messages = state?.messages ?? [];
    const lastId = messages.length > 0 ? messages[messages.length - 1].id : null;
    const unread = chatOpen ? 0 : messages.length - 1 - messages.findIndex(message => message.id === seenId);

    const activeMap = session?.activeMap ?? null;
    const previewMap = preview == null ? null : maps.find(map => map.id === preview) ?? null;
    const viewedMap: LiveMapResponse | null = isGm && preview !== undefined
        ? (previewMap && { id: previewMap.id, name: previewMap.name, width: previewMap.width, height: previewMap.height, grid: previewMap.grid, fog: previewMap.fog })
        : activeMap;
    const viewedId = viewedMap?.id ?? null;
    const image = useMapImage(campaignId, viewedId);

    // Load the tokens of the map on screen (again after a reconnect).
    useEffect(() => {
        if (viewedId == null) {
            return;
        }
        let cancelled = false;
        Promise.all([getTokens(campaignId, viewedId), getCombat(campaignId, viewedId)])
            .then(([tokens, combat]) => {
                if (!cancelled) {
                    setTokenState({ mapId: viewedId, tokens });
                    setCombatState(combat);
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
    const combat = combatState?.mapId === viewedId ? combatState : null;
    // The socket handler is created per render, but events can arrive between renders.
    const viewedIdRef = useRef(viewedId);
    useEffect(() => {
        viewedIdRef.current = viewedId;
    }, [viewedId]);
    const canShareView = isGm && !!session && !!activeMap && viewedId === activeMap.id;
    const draft = gridDraft && gridDraft.mapId === viewedId ? gridDraft.grid : null;
    const grid = draft ?? viewedMap?.grid ?? null;
    const fogOpen = isGm && !draft && viewedId != null && fogPanel === viewedId;
    const fogShape = fogOpen && viewedMap?.fog.enabled ? fogTool.shape : null;
    const drawOpen = !draft && !fogOpen && viewedId != null && drawPanel === viewedId;
    const activeTool = grid && !draft && !fogOpen && !drawOpen ? tool : null;
    const visiblePings = pings.filter(p => p.mapId === viewedId);
    const visibleSelection = new Set((tokens ?? []).filter(token => selected.has(token.id)).map(token => token.id));
    const selectedTokens = (tokens ?? []).filter(token => visibleSelection.has(token.id));
    const selectedEnemies = selectedTokens.filter(token => token.kind === "ENEMY");
    // Whose turn it is: a token, or a group of enemies acting together.
    const actingToken = campaign?.initiativeEnabled ? (tokens ?? []).find(token => token.id === combat?.turnTokenId) : undefined;
    const actingIds = new Set(actingToken ? (tokens ?? []).filter(token => token === actingToken || sameTurn(actingToken, token)).map(token => token.id) : []);

    const board = useMapDrawings(campaignId, viewedId, tokenReload + reloadKey, fail);
    const mayDraw = isGm || board.playersDraw;
    const drawTool = !mayDraw && drawing.tool !== "ERASER" ? null : drawing.tool;

    function changeDrawing(next: DrawSettings) {
        setDrawing(next);
        localStorage.setItem(DRAW_KEY, JSON.stringify(next));
        setDrawingsHidden(false);
    }

    function toggleDrawPanel() {
        if (!drawOpen) {
            setGridDraft(null);
            setFogPanel(null);
            setFitting(false);
            if (window.innerWidth < 768) {
                setPanelCollapsed(true); // it covers the map there
            }
            setDrawing(current => ({ ...current, tool: mayDraw ? current.tool === "ERASER" ? "PEN" : current.tool ?? "PEN" : "ERASER" }));
        }
        setDrawPanel(drawOpen ? null : viewedId);
    }

    function applyTokens(mapId: string, change: (tokens: MapTokenResponse[]) => MapTokenResponse[]) {
        setTokenState(current => current && current.mapId === mapId ? { mapId, tokens: change(current.tokens) } : current);
    }

    function applyFog(mapId: string, fog: MapFog) {
        setMaps(current => current.map(map => map.id === mapId ? { ...map, fog: newerFog(map.fog, fog) } : map));
        setState(current => {
            const shown = current?.session?.activeMap;
            return current?.session && shown?.id === mapId
                ? { ...current, session: { ...current.session, activeMap: { ...shown, fog: newerFog(shown.fog, fog) } } }
                : current;
        });
    }

    /** Follows the GM's "look here", when it's for the map on this screen and from someone else. */
    function followView(mapId: string, x: number, y: number, zoom: number, username: string, name: string) {
        if (mapId !== viewedIdRef.current || username === myUsername) {
            return;
        }
        viewer.current?.goTo(x, y, zoom);
        setViewNotice(`${name} moved your view`);
        window.clearTimeout(noticeTimer.current);
        noticeTimer.current = window.setTimeout(() => setViewNotice(""), 2_500);
    }

    function handleEvent(event: LiveEvent) {
        if (event.type === "MESSAGE" && event.message) {
            const message = event.message;
            setState(current => current?.session?.id === message.liveSessionId
                ? { ...current, messages: merge(current.messages, [message]) }
                : current);
        } else if (event.type === "MAP_CHANGED" && event.session) {
            const changed = event.session;
            const shownMap = changed.activeMap;
            setState(current => {
                if (current?.session?.id !== changed.id) {
                    return current;
                }
                const before = current.session.activeMap;
                return {
                    ...current,
                    session: shownMap && before?.id === shownMap.id
                        ? { ...changed, activeMap: { ...shownMap, fog: newerFog(before.fog, shownMap.fog) } }
                        : changed
                };
            });
            if (shownMap) {
                setMaps(current => current.map(map => map.id === shownMap.id
                    ? { ...map, grid: shownMap.grid, fog: newerFog(map.fog, shownMap.fog) } : map));
            }
            // A GM previewing the map that is now shown goes back to following the table.
            setPreview(current => (current === (changed.activeMap?.id ?? null) ? undefined : current));
        } else if (event.type === "CHARACTERS_CHANGED") {
            setCharacterReload(key => key + 1);
        } else if (event.type === "HANDOUTS_CHANGED" || event.type === "HANDOUT_SHOWN") {
            // The personal queue carries every campaign's events.
            if (event.campaignId === campaignId) {
                setHandoutsVersion(version => version + 1);
                if (event.type === "HANDOUT_SHOWN" && event.handoutId) {
                    setOpenHandout(event.handoutId);
                }
            }
        } else if (event.type === "SAFETY_CHANGED") {
            setSafetyVersion(version => version + 1);
        } else if (event.type === "LOOT_CHANGED") {
            // What only GMs may notice comes on the personal queue, which carries every campaign.
            if (event.campaignId === campaignId) {
                setLootVersion(version => version + 1);
            }
        } else if (event.type === "SCREEN_CHANGED") {
            if (event.campaignId === campaignId) {
                setScreenVersion(version => version + 1);
            }
        } else if (event.type === "SCHEDULE_CHANGED") {
            // The schedule is on the campaign page only.
            return;
        } else if (event.type === "X_CARD") {
            if (event.campaignId === campaignId && event.tapId) {
                setXCard(event.tapId);
            }
        } else if (event.type === "PING" && event.signal) {
            const shown: LivePing = { ...event.signal, key: ++pingKey.current };
            setPings(current => [...current.slice(-19), shown]);
            window.setTimeout(() => setPings(current => current.filter(p => p.key !== shown.key)), PING_MS);
        } else if (event.type === "MEASURE" && event.signal?.shape) {
            const { shape, toX = 0, toY = 0 } = event.signal;
            if (event.signal.username === myUsername) {
                return; // already on this screen
            }
            const shown: LiveMeasure = { ...event.signal, shape, toX, toY, key: ++pingKey.current };
            // One per person: a new one replaces their last.
            setMeasures(current => [...current.filter(m => m.username !== shown.username), shown]);
            window.setTimeout(() => setMeasures(current => current.filter(m => m.key !== shown.key)), MEASURE_MS);
        } else if (event.type === "VIEW" && event.signal) {
            followView(event.signal.mapId, event.signal.x, event.signal.y, event.signal.zoom ?? 1, event.signal.username, event.signal.name);
        } else if (event.type === "COMBAT_CHANGED" && event.combat) {
            const changed = event.combat;
            if (changed.mapId === viewedIdRef.current) {
                setCombatState(changed);
            }
        } else if (event.type === "FOG_CHANGED" && event.mapId != null && event.fog) {
            applyFog(event.mapId, event.fog);
        } else if (event.type === "DRAWINGS_CHANGED") {
            if (event.mapId != null && event.drawings) {
                board.apply(event.mapId, event.drawings);
            } else {
                board.reload();
            }
        } else if (event.type === "TOKEN_REMOVED" && event.mapId != null) {
            const gone = new Set(event.removedTokenIds ?? []);
            applyTokens(event.mapId, list => list.filter(token => !gone.has(token.id)));
        } else if (event.type === "TOKEN_MOVED" && event.mapId != null) {
            applyTokens(event.mapId, list => placeTokens(list, event.tokens ?? []));
        } else if (event.type.startsWith("TOKEN_") && event.mapId != null) {
            applyTokens(event.mapId, list => upsert(list, event.tokens ?? []));
        } else {
            // Started or ended: reload to pick up the new state.
            setReloadKey(key => key + 1);
        }
    }

    // Reload on every (re)connect, to catch anything missed while offline.
    const connection = useLiveSocket(campaignId, handleEvent, () => setReloadKey(key => key + 1));

    async function handlePing(fx: number, fy: number) {
        const now = currentTime();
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

    async function handleMeasure(shape: MeasureShape, from: MapPoint, to: MapPoint) {
        if (viewedId == null || (!session && !isGm)) {
            return;
        }
        try {
            await shareMeasure(campaignId, viewedId, shape, from, to);
        } catch {
            // It still shows on this screen; the others see the next one.
        }
    }

    /** A change of the fog of the map on screen; its answer and its live event carry the same. */
    async function changeFog(change: (mapId: string) => Promise<MapFog>) {
        if (viewedId == null) {
            return;
        }
        setActionError("");
        try {
            applyFog(viewedId, await change(viewedId));
        } catch (err) {
            fail(err, "Could not change the fog.");
        }
    }

    async function handleFog(change: (mapId: string) => Promise<MapFog>) {
        setBusy(true);
        await changeFog(change);
        setBusy(false);
    }

    function toggleFogPanel() {
        setGridDraft(null);
        setFitting(false);
        setDrawPanel(null);
        setFogPanel(fogOpen ? null : viewedId);
    }

    function toggleGridPanel() {
        setFogPanel(null);
        setDrawPanel(null);
        setFitting(false);
        setGridDraft(draft || !viewedMap ? null : {
            mapId: viewedMap.id,
            grid: viewedMap.grid ?? {
                cell: Math.max(8, Math.round(Math.min(viewedMap.width, viewedMap.height) / 14)),
                offsetX: 0, offsetY: 0, visible: true, snap: true, distance: 5, unit: "ft", diagonals: "EQUAL"
            }
        });
    }

    async function handleSaveGrid(next: MapGrid | null) {
        if (viewedId == null) {
            return;
        }
        setBusy(true);
        setActionError("");
        try {
            const saved = await setMapGrid(campaignId, viewedId, next);
            setMaps(current => current.map(map => map.id === saved.id ? saved : map));
            setState(current => current?.session?.activeMap?.id === saved.id
                ? { ...current, session: { ...current.session, activeMap: { ...current.session.activeMap, grid: saved.grid } } }
                : current);
            setGridDraft(null);
            setFitting(false);
        } catch (err) {
            fail(err, "Could not save the grid.");
        } finally {
            setBusy(false);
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
            applyTokens(mapId, list => placeTokens(list, saved));
            if (isGm && recordUndo) {
                pushUndo({ kind: "move", mapId, before });
            }
        } catch (err) {
            fail(err, "Could not move that.");
            setTokenReload(key => key + 1);
        }
    }

    /** Where a new token goes: into its squares if the grid snaps. */
    function onGrid(point: { fx: number; fy: number }, size: CreatureSize) {
        if (!viewedMap || !grid?.snap) {
            return point;
        }
        const { x, y } = snapCentre({ x: point.fx, y: point.fy }, squaresOf(size), grid, viewedMap);
        return { fx: x, fy: y };
    }

    async function handlePlace(data: TokenDragData, at?: { fx: number; fy: number }) {
        if (viewedId == null) {
            return;
        }
        const mapId = viewedId;
        const placed = data.kind === "PC"
            ? characters.find(character => character.id === data.characterId)
            : npcs.find(npc => npc.id === data.npcId);
        const point = onGrid(at ?? viewer.current?.screenCenter() ?? { fx: 0.5, fy: 0.5 }, placed?.creatureSize ?? "MEDIUM");
        setActionError("");
        try {
            const added = await addTokens(campaignId, mapId, { kind: data.kind, characterId: data.characterId, npcId: data.npcId, x: point.fx, y: point.fy });
            applyTokens(mapId, list => upsert(list, added));
            setSelected(new Set(added.map(token => token.id)));
        } catch (err) {
            fail(err, "Could not place that.");
        }
    }

    async function handleAddEnemies({ name, count, maxHp, hpDice, playerName, hidden, size }: EnemyAdd): Promise<string | null> {
        if (viewedId == null) {
            return "Pick a map first.";
        }
        const mapId = viewedId;
        const point = onGrid(viewer.current?.screenCenter() ?? { fx: 0.5, fy: 0.5 }, size);
        try {
            const added = await addTokens(campaignId, mapId, {
                kind: "ENEMY", name, count, x: point.fx, y: point.fy, maxHp: maxHp ?? undefined, hidden, creatureSize: size,
                hpDice: hpDice ?? undefined, playerName: playerName ?? undefined
            });
            applyTokens(mapId, list => upsert(list, added));
            setSelected(new Set(added.map(token => token.id)));
            return null;
        } catch (err) {
            return getErrorMessage(err, "Could not add the enemies.");
        }
    }

    /** GM: damage, healing or conditions for many; Ctrl+Z puts their HP and conditions back. Returns a note. */
    async function handleBulk(request: BulkTokenRequest): Promise<string> {
        if (viewedId == null || !tokens) {
            return "";
        }
        const mapId = viewedId;
        const before = new Map(tokens.map(token => [token.id, token]));
        setActionError("");
        try {
            const saved = await bulkTokens(campaignId, mapId, request);
            applyTokens(mapId, list => upsert(list, saved));
            if (saved.length > 0) {
                pushUndo({ kind: "change", mapId, before: saved.map(token => before.get(token.id)!).filter(Boolean) });
            }
            const left = request.tokenIds.length - saved.length;
            return `Changed ${saved.length}.` + (left > 0
                ? ` ${left} left as they were: ${request.damage || request.heal ? "no HP of their own, HP on a sheet, or nothing to change" : "conditions on a sheet, or nothing to change"}.`
                : "") + " Ctrl+Z undoes.";
        } catch (err) {
            return getErrorMessage(err, "Could not change them.");
        }
    }

    /** GM: the selected enemies become one group. */
    async function handleGroup(ids: string[]) {
        if (viewedId == null || ids.length === 0) {
            return;
        }
        const mapId = viewedId;
        setActionError("");
        try {
            const saved = await groupTokens(campaignId, mapId, ids);
            applyTokens(mapId, list => upsert(list, saved));
        } catch (err) {
            fail(err, "Could not group those.");
        }
    }

    async function handleUngroup(groupIds: string[]) {
        if (viewedId == null) {
            return;
        }
        const mapId = viewedId;
        setActionError("");
        try {
            for (const groupId of groupIds) {
                const saved = await ungroupTokens(campaignId, mapId, groupId);
                applyTokens(mapId, list => upsert(list, saved));
            }
        } catch (err) {
            fail(err, "Could not ungroup those.");
        }
    }

    async function handleGroupChange(groupId: string, request: UpdateTokenGroupRequest) {
        if (viewedId == null) {
            return;
        }
        const mapId = viewedId;
        setActionError("");
        try {
            const saved = await updateTokenGroup(campaignId, mapId, groupId, request);
            applyTokens(mapId, list => upsert(list, saved));
        } catch (err) {
            fail(err, "Could not change that group.");
        }
    }

    async function handleUpdate(tokenId: string, request: UpdateTokenRequest) {
        if (viewedId == null) {
            return;
        }
        const mapId = viewedId;
        setActionError("");
        try {
            const saved = await updateToken(campaignId, mapId, tokenId, request);
            applyTokens(mapId, list => upsert(list, [saved]));
            // A token that takes up other squares now has to line up with them.
            if ((request.creatureSize || request.size) && grid?.snap && viewedMap && !saved.locked) {
                const place = snapResized(saved, saved.size, grid, viewedMap);
                const moved = await moveTokens(campaignId, mapId, [{ id: saved.id, ...place, version: saved.version }]);
                applyTokens(mapId, list => placeTokens(list, moved));
            }
        } catch (err) {
            fail(err, "Could not change that token.");
        }
    }

    /** The picture picker shows what goes wrong. The events bring characters' and NPCs' tokens up to date. */
    async function handlePicture(token: MapTokenResponse, picture: Blob | null, others: MapTokenResponse[]) {
        if (token.characterId) {
            await setCharacterPicture(campaignId, token.characterId, picture);
        } else if (token.npcId) {
            await setNpcPicture(campaignId, token.npcId, picture);
        } else {
            const saved = await setEnemyPicture(campaignId, token.mapId, [token, ...others].map(({ id }) => id), picture);
            applyTokens(token.mapId, list => upsert(list, saved));
            return;
        }
        setTokenReload(key => key + 1);
    }

    /** Changes a character's sheet; the events that follow bring its token and the party up to date. */
    async function handlePlay(member: PartyMember, action: SheetPlayAction): Promise<boolean> {
        setPlaying(true);
        setActionError("");
        try {
            await playSheet(member, action);
            return true;
        } catch (err) {
            fail(err, "Could not change the sheet.");
            return false;
        } finally {
            setPlaying(false);
            setCharacterReload(key => key + 1);
        }
    }

    /** Runs one step of the combat; its event also reaches everyone else. */
    async function runCombat(fallback: string, action: (mapId: string) => Promise<void>) {
        if (viewedId == null || combatBusy) {
            return;
        }
        setCombatBusy(true);
        setActionError("");
        try {
            await action(viewedId);
        } catch (err) {
            fail(err, fallback);
            setTokenReload(key => key + 1);
        } finally {
            setCombatBusy(false);
        }
    }

    async function handleRemove(ids: string[]) {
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
                applyTokens(step.mapId, list => placeTokens(list, saved));
            } else if (step.kind === "change") {
                for (const token of step.before) {
                    const back = await updateToken(campaignId, step.mapId, token.id, {
                        ...(token.hp != null ? { hp: token.hp } : {}), conditions: token.conditions
                    });
                    applyTokens(step.mapId, list => upsert(list, [back]));
                }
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

    function pick(tokenId: string) {
        const token = tokens?.find(candidate => candidate.id === tokenId);
        if (!token) {
            return;
        }
        setSelected(new Set([tokenId]));
        viewer.current?.centerOn(token.x, token.y);
        setPulse(current => ({ id: tokenId, key: (current?.key ?? 0) + 1 }));
    }

    function handleSelect(tokenId: string, additive: boolean) {
        setSelected(current => toggleSelection(current, tokenId, additive));
    }

    function handleBoxSelect(box: MapBox, additive: boolean) {
        const inside = tokensInBox(tokens ?? [], box);
        setSelected(current => new Set([...(additive ? current : []), ...inside]));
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
            // An open window (a handout) has the keys to itself.
            if (isTyping(event.target) || hasOwnKeys(event.target) || event.altKey || document.querySelector("dialog[open]")) {
                return;
            }
            const key = event.key.toLowerCase();
            if ((event.ctrlKey || event.metaKey) && key === "g") {
                const enemies = (tokens ?? []).filter(token => visibleSelection.has(token.id) && token.kind === "ENEMY");
                if (isGm && enemies.length > 0) {
                    event.preventDefault();
                    if (event.shiftKey) {
                        void handleUngroup([...new Set(enemies.flatMap(token => token.groupId ?? []))]);
                    } else {
                        void handleGroup(enemies.map(token => token.id));
                    }
                }
                return;
            }
            if ((event.ctrlKey || event.metaKey) && drawOpen && (key === "z" || key === "y")) {
                event.preventDefault();
                void board.replay(key === "y" || event.shiftKey ? "redo" : "undo");
                return;
            }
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
            } else if (key === "m" && grid && !draft && !fogOpen && !drawOpen) {
                setTool(current => current === "RULER" ? null : "RULER");
            } else if (key === "d" && viewedMap && !event.repeat) {
                toggleDrawPanel();
            } else if (key === "e" && drawOpen) {
                changeDrawing({ ...drawing, tool: drawTool === "ERASER" && mayDraw ? "PEN" : "ERASER" });
            } else if (key === "escape") {
                if (drawOpen) {
                    if (drawTool) {
                        setDrawing(current => ({ ...current, tool: null }));
                    } else {
                        setDrawPanel(null);
                    }
                } else if (activeTool) {
                    setTool(null);
                } else if (fogShape) {
                    setFogTool(current => ({ ...current, shape: null }));
                } else if (fogOpen) {
                    setFogPanel(null);
                } else {
                    setSelected(new Set());
                }
            } else if (key === "tab" && list.length > 0) {
                const next = nextTokenId(list, chosen.length > 0 ? chosen[chosen.length - 1].id : null, event.shiftKey);
                if (next != null) {
                    pick(next);
                }
            } else if ((key === "delete" || key === "backspace") && isGm && chosen.length > 0) {
                void handleRemove(chosen.map(token => token.id));
            } else if (key.startsWith("arrow") && chosen.length > 0) {
                const movable = chosen.filter(canMove);
                void handleMoveEnd(grid?.snap && viewedMap
                    ? nudgeOnGrid(movable, key, event.shiftKey, grid, viewedMap)
                    : nudge(movable, key, event.shiftKey));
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

    async function handleShowMap(mapId: string | null) {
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

    // Only characters whose sheets this user may change are in the party.
    const sheetChoices = characters.filter(character => party.some(member => member.characterId === character.id));

    function showSheet(characterId: string | null) {
        if (characterId === openSheet
            || (sheetUnsaved.current && !window.confirm("Discard your changes to this sheet?"))) {
            return;
        }
        setOpenSheet(characterId);
        if (characterId) {
            setLastSheet(characterId);
        }
    }

    function toggleSheet() {
        const chosen = selectedTokens.length === 1 ? selectedTokens[0].characterId : null;
        const next = sheetChoices.find(character => character.id === chosen)
            ?? sheetChoices.find(character => character.id === lastSheet)
            ?? sheetChoices.find(character => character.ownerUsername === myUsername)
            ?? sheetChoices[0];
        showSheet(openSheet ? null : next?.id ?? null);
    }

    // An open sheet may hold edits, so it stays when a reload fails or the session ends.
    if (loadError && !(campaign && openSheet)) {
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
    const handouts = (
        <TableHandouts
            campaignId={campaignId}
            canManage={isGm}
            myUsername={myUsername ?? ""}
            version={handoutsVersion + reloadKey}
            openId={openHandout}
            onOpen={setOpenHandout}
            className={toolButton}
            onScreen={isGm && tableScreen.screen?.code ? {
                id: tableScreen.screen.handoutId,
                show: async id => tableScreen.setScreen(await showOnScreen(campaignId, id))
            } : undefined}
        />
    );

    const loot = (
        <TableLoot campaignId={campaignId} canManage={isGm} version={`${lootVersion}-${characterReload}-${reloadKey}`} className={toolButton} />
    );

    const safety = (
        <TableSafety campaignId={campaignId} canManage={isGm} version={safetyVersion + reloadKey} live={!!session} className={toolButton} />
    );

    // Players wait for the GM; the GM can always open the table to set things up.
    if (!session && !isGm && !openSheet) {
        return (
            <div className="mx-auto max-w-xl">
                <Link to={campaignPath(campaign)} className="text-sm text-zinc-500 hover:text-zinc-900 dark:hover:text-zinc-100">
                    ← {campaign.name}
                </Link>
                <section className="mt-4 rounded-xl border border-zinc-200 p-8 text-center dark:border-zinc-800">
                    <Radio className="mx-auto text-zinc-400" />
                    <h2 className="mt-2 text-lg font-semibold text-zinc-900 dark:text-zinc-100">No live session is running</h2>
                    <p className="mt-1 text-sm text-zinc-500">This page updates by itself when your GM starts one.</p>
                    <p className="mt-4 flex items-center justify-center gap-1.5 text-xs text-zinc-500" role="status">
                        <span className={`h-2 w-2 rounded-full ${status.dot}`} /> {status.label}
                    </p>
                    <div className="mt-4 flex justify-center gap-2">{safety}{loot}{handouts}</div>
                </section>
            </div>
        );
    }

    return (
        // Fill the whole content area: cancel the layout's padding and stop the page from scrolling.
        <div className="-m-6 flex h-[calc(100vh-4rem)] flex-col overflow-hidden">
            {xCard && <XCardNotice key={xCard} campaignId={campaignId} tapId={xCard} onClose={() => setXCard(null)} />}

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
                <Link to={campaignPath(campaign)} className="text-sm text-zinc-500 hover:text-zinc-900 dark:hover:text-zinc-100" title={campaign.name}>
                    ←<span className="hidden sm:inline"> {campaign.name}</span>
                </Link>
                <div className="min-w-0">
                    {session ? (
                        <p className="truncate text-sm font-semibold text-zinc-900 dark:text-zinc-100">
                            <span className="text-indigo-600 dark:text-indigo-400">Session {session.sessionNumber}:</span> {session.sessionTitle}
                        </p>
                    ) : (
                        <p className="truncate text-sm font-semibold text-zinc-900 dark:text-zinc-100">
                            {isGm ? "Table setup" : "The session has ended"} {isGm && <span className="font-normal text-zinc-500">· not live</span>}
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
                            mapsLink={sectionPath(campaign, "maps")}
                            maps={maps}
                            viewedId={viewedId}
                            activeId={activeMap?.id ?? null}
                            busy={busy}
                            canShow={!!session}
                            onView={mapId => setPreview(session && mapId === (activeMap?.id ?? null) ? undefined : mapId)}
                            onShow={mapId => void handleShowMap(mapId)}
                        />
                    )}
                    {(sheetChoices.length > 0 || openSheet) && (
                        <button
                            type="button"
                            onClick={toggleSheet}
                            aria-pressed={!!openSheet}
                            aria-label="Character sheet"
                            title={openSheet ? "Close the character sheet" : "Character sheet beside the map"}
                            className={`${toolButton} ${openSheet ? "ring-2 ring-indigo-500" : ""}`}
                        >
                            <FileText size={16} />
                        </button>
                    )}
                    {safety}
                    {loot}
                    {handouts}
                    {isGm && <TableScreenButton campaignId={campaignId} control={tableScreen} className={toolButton} />}
                    {viewedMap && (
                        <div className="flex gap-1">
                            {isGm && (
                                <button type="button" onClick={() => void handleUndo()} disabled={undoCount === 0} aria-label="Undo ( Ctrl+Z )" title="Undo the last move or removal ( Ctrl+Z )" className={toolButton}>
                                    <Undo2 size={16} />
                                </button>
                            )}
                            {isGm && (
                                <button
                                    type="button"
                                    onClick={toggleGridPanel}
                                    aria-pressed={!!draft}
                                    aria-label="Set up the grid"
                                    title="Set up the grid"
                                    className={`${toolButton} ${draft ? "ring-2 ring-indigo-500" : ""}`}
                                >
                                    <Grid3x3 size={16} />
                                </button>
                            )}
                            {isGm && (
                                <button
                                    type="button"
                                    onClick={toggleFogPanel}
                                    aria-pressed={fogOpen}
                                    aria-label="Fog of war"
                                    title={viewedMap.fog.enabled ? "Fog of war (on)" : "Fog of war"}
                                    className={`${toolButton} ${fogOpen ? "ring-2 ring-indigo-500" : ""}`}
                                >
                                    {viewedMap.fog.enabled ? <CloudFog size={16} /> : <Cloud size={16} />}
                                </button>
                            )}
                            <button
                                type="button"
                                onClick={toggleDrawPanel}
                                aria-pressed={drawOpen}
                                aria-label="Draw on the map ( D )"
                                title="Draw on the map ( D )"
                                className={`${toolButton} ${drawOpen ? "ring-2 ring-indigo-500" : ""}`}
                            >
                                <Pencil size={16} />
                            </button>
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
                            {isGm && selectedEnemies.length > 1 && (
                                <button
                                    type="button"
                                    onClick={() => void handleGroup(selectedEnemies.map(token => token.id))}
                                    aria-label="Group the selected enemies ( Ctrl+G )"
                                    title="Group the selected enemies ( Ctrl+G )"
                                    className={toolButton}
                                >
                                    <GroupIcon size={16} />
                                </button>
                            )}
                            <button
                                type="button"
                                onClick={() => setPlates(current => PLATE_MODES[(PLATE_MODES.indexOf(current) + 1) % PLATE_MODES.length])}
                                aria-label={`Names on enemies and NPCs: ${PLATE_LABELS[plates]}`}
                                title={`Names on enemies and NPCs: ${PLATE_LABELS[plates]} (click to change). Characters always show theirs`}
                                className={toolButton}
                            >
                                {plates === "never" ? <CaptionsOff size={16} /> : <Captions size={16} />}
                            </button>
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
                            className="btn btn-sm btn-danger"
                        >
                            <Square size={13} /> End<span className="hidden sm:inline"> session</span>
                        </button>
                    ) : (
                        <button
                            onClick={handleStart}
                            disabled={busy}
                            className="btn btn-sm btn-primary"
                        >
                            <Play size={13} /> {busy ? "Starting…" : "Start session"}
                        </button>
                    ))}
                </div>
                {loadError && <p className="w-full text-sm text-red-500" role="alert">{loadError}</p>}
                {actionError && (
                    <p className="w-full text-sm text-red-500" role="alert">
                        {actionError}
                        <button type="button" onClick={() => setActionError("")} className="ml-2 text-xs underline">dismiss</button>
                    </p>
                )}
            </div>

            <div className="@container relative flex min-h-0 flex-1">

                {/* On phones the open panel floats over the map as a drawer. */}
                <div className={panelCollapsed ? "hidden md:block" : "absolute inset-y-0 left-0 z-30 shadow-2xl md:static md:shadow-none"}>
                    <TablePanel
                        campaignId={campaignId}
                        characters={characters}
                        party={party}
                        playing={playing}
                        onPlay={handlePlay}
                        onOpenSheet={showSheet}
                        npcs={npcs}
                        tokens={viewedMap ? tokens ?? [] : null}
                        isGm={isGm}
                        myUsername={myUsername}
                        collapsed={panelCollapsed}
                        onCollapsedChange={setPanelCollapsed}
                        selected={visibleSelection}
                        initiative={viewedId != null && campaign.initiativeEnabled && (
                            <InitiativePanel
                                tokens={tokens ?? []}
                                combat={combat}
                                isGm={isGm}
                                myUsername={myUsername}
                                busy={combatBusy}
                                onPick={pick}
                                onRoll={(ids, dice) => void runCombat("Could not roll initiative.", async mapId => {
                                    const rolled = await rollInitiative(campaignId, mapId, ids, dice);
                                    applyTokens(mapId, list => upsert(list, rolled));
                                })}
                                onSetScore={(tokenId, initiative) => void handleUpdate(tokenId, initiative == null ? { clearInitiative: true } : { initiative })}
                                onStart={() => void runCombat("Could not start combat.", async mapId => setCombatState(await startCombat(campaignId, mapId)))}
                                onNext={() => void runCombat("Could not end the turn.", async mapId => setCombatState(await nextTurn(campaignId, mapId, combat?.turnTokenId ?? null)))}
                                onPrevious={() => void runCombat("Could not go back.", async mapId => setCombatState(await previousTurn(campaignId, mapId)))}
                                onEnd={() => void runCombat("Could not end combat.", async mapId => {
                                    await endCombat(campaignId, mapId);
                                    setCombatState({ mapId, round: 0, turnTokenId: null });
                                    applyTokens(mapId, list => list.map(token => ({ ...token, initiative: null })));
                                })}
                            />
                        )}
                        onPick={pick}
                        onPlace={data => void handlePlace(data)}
                        onAddEnemies={handleAddEnemies}
                        onUpdate={(tokenId, request) => void handleUpdate(tokenId, request)}
                        onPicture={handlePicture}
                        onRemove={tokenId => void handleRemove([tokenId])}
                        onGroupChange={(groupId, request) => void handleGroupChange(groupId, request)}
                        onUngroup={groupId => void handleUngroup([groupId])}
                        onSelectMany={ids => setSelected(new Set(ids))}
                        onRemoveMany={ids => void handleRemove(ids)}
                        onHover={ids => setHovered(new Set(ids))}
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

                    {viewedMap?.grid && !draft && !fogOpen && !drawOpen && (
                        <div role="toolbar" aria-label="Measuring tools" className="absolute left-2 top-2 z-20 flex flex-col gap-1">
                            {MEASURE_TOOLS.map(({ shape, label, icon: Icon }) => (
                                <button
                                    key={shape}
                                    type="button"
                                    onClick={() => setTool(current => current === shape ? null : shape)}
                                    aria-pressed={tool === shape}
                                    aria-label={`Measure: ${label}`}
                                    title={`Measure: ${label}. Drag on the map (Shift for whole squares); right-drag moves the map, Esc puts the tool away`}
                                    className={`${toolButton} bg-white shadow dark:bg-zinc-950 ${tool === shape ? "ring-2 ring-indigo-500" : ""}`}
                                >
                                    <Icon size={16} />
                                </button>
                            ))}
                        </div>
                    )}

                    {isGm && draft && viewedMap && (
                        <GridPanel
                            draft={draft}
                            onDraft={next => setGridDraft({ mapId: viewedMap.id, grid: next })}
                            fitting={fitting}
                            fitCount={fitCount}
                            onFitCount={setFitCount}
                            onFit={() => setFitting(value => !value)}
                            hasGrid={!!viewedMap.grid}
                            busy={busy}
                            onSave={() => void handleSaveGrid(draft)}
                            onRemove={() => void handleSaveGrid(null)}
                            onClose={toggleGridPanel}
                        />
                    )}

                    {fogOpen && viewedMap && (
                        <FogPanel
                            enabled={viewedMap.fog.enabled}
                            tool={fogTool}
                            onTool={setFogTool}
                            busy={busy}
                            onEnable={enabled => void handleFog(mapId => setMapFog(campaignId, mapId, enabled))}
                            onFill={reveal => void handleFog(mapId => fillMapFog(campaignId, mapId, reveal))}
                            onClose={toggleFogPanel}
                        />
                    )}

                    {drawOpen && viewedMap && (
                        <DrawPanel
                            settings={{ ...drawing, tool: drawTool }}
                            onSettings={changeDrawing}
                            drawings={board.drawings}
                            isGm={isGm}
                            myUsername={myUsername}
                            playersDraw={board.playersDraw}
                            onPlayersDraw={allowed => void board.setPlayersDraw(allowed)}
                            hasGrid={!!grid}
                            hidden={drawingsHidden}
                            onHidden={setDrawingsHidden}
                            canUndo={board.canUndo}
                            canRedo={board.canRedo}
                            onReplay={step => void board.replay(step)}
                            onClear={username => void board.clear(username)}
                            onShow={() => void board.show()}
                            onClose={() => setDrawPanel(null)}
                        />
                    )}

                    {isGm && selectedTokens.length > 1 && (
                        <SelectionBar
                            // A fresh bar (saves unmarked) for another selection.
                            key={[...visibleSelection].sort().join()}
                            tokens={selectedTokens}
                            onApply={handleBulk}
                            onGroup={selectedEnemies.length > 1 ? () => void handleGroup(selectedEnemies.map(token => token.id)) : undefined}
                            onRemove={() => void handleRemove(selectedTokens.map(token => token.id))}
                            onClear={() => setSelected(new Set())}
                        />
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
                            overlay={scale => (
                                <>
                                {/* Not only once the tokens are here: the fog covers the picture from the start. */}
                                {viewedMap.fog.enabled && (
                                    <FogLayer fog={viewedMap.fog} width={viewedMap.width} height={viewedMap.height} seeThrough={isGm} />
                                )}
                                {tokens && <>
                                {grid && (grid.visible || draft) && (
                                    <GridLayer grid={grid} width={viewedMap.width} height={viewedMap.height} scale={scale} />
                                )}
                                {!drawingsHidden && (
                                    <DrawLayer
                                        // A fresh layer per tool, so a half-written text never stays.
                                        key={`draw-${drawOpen ? drawTool : null}`}
                                        drawings={board.drawings}
                                        settings={drawOpen ? { ...drawing, tool: drawTool } : null}
                                        grid={grid}
                                        width={viewedMap.width}
                                        height={viewedMap.height}
                                        scale={scale}
                                        eraseOnly={isGm && !drawing.onlyMine ? undefined : myUsername}
                                        onDraw={board.add}
                                        onErase={board.erase}
                                    />
                                )}
                                <TokenLayer
                                    pictureOf={token => tokenPicture(campaignId, token)}
                                    tokens={tokens}
                                    width={viewedMap.width}
                                    height={viewedMap.height}
                                    scale={scale}
                                    selected={visibleSelection}
                                    canMove={canMove}
                                    onSelect={handleSelect}
                                    onMoveEnd={moves => void handleMoveEnd(moves)}
                                    pulse={pulse}
                                    grid={grid}
                                    acting={actingIds}
                                    highlighted={hovered}
                                    plates={plates}
                                />
                                {grid && (
                                    <MeasureLayer
                                        // A fresh layer per tool, so an old shape never comes back.
                                        key={activeTool ?? "none"}
                                        grid={grid}
                                        width={viewedMap.width}
                                        height={viewedMap.height}
                                        scale={scale}
                                        tool={activeTool}
                                        shared={measures.filter(m => m.mapId === viewedId)}
                                        myUsername={myUsername}
                                        onMeasure={(shape, from, to) => void handleMeasure(shape, from, to)}
                                    />
                                )}
                                {draft && fitting && (
                                    <FitLayer
                                        width={viewedMap.width}
                                        height={viewedMap.height}
                                        scale={scale}
                                        onBox={(a, b) => {
                                            const fit = gridFromBox(a, b, fitCount, viewedMap);
                                            if (fit) {
                                                setGridDraft({ mapId: viewedMap.id, grid: { ...draft, ...fit } });
                                                setFitting(false);
                                            }
                                        }}
                                    />
                                )}
                                {fogShape && (
                                    <FogPaintLayer
                                        key={fogShape}
                                        tool={fogShape}
                                        reveal={fogTool.reveal}
                                        radius={fogTool.radius}
                                        grid={grid}
                                        width={viewedMap.width}
                                        height={viewedMap.height}
                                        scale={scale}
                                        onPaint={stroke => changeFog(mapId => paintMapFog(campaignId, mapId, stroke))}
                                    />
                                )}
                                <PingLayer pings={visiblePings} width={viewedMap.width} height={viewedMap.height} scale={scale} />
                                </>}
                                </>
                            )}
                        />
                    ) : (
                        <div className="flex h-full flex-col items-center justify-center gap-2 p-6 text-center text-sm text-zinc-500">
                            <MapIcon size={28} className="text-zinc-400" />
                            {isGm
                                ? maps.length > 0
                                    ? session ? "No map is shown. Pick one at the top, then Show to players." : "Pick a map at the top to set it up."
                                    : <span>No maps yet. Upload some in the <Link to={sectionPath(campaign, "maps")} className="underline">campaign's Maps page</Link>.</span>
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

                {openSheet && (
                    <SheetPanel
                        campaignId={campaignId}
                        characterId={openSheet}
                        choices={sheetChoices}
                        onChoose={showSheet}
                        link={sheetPath(campaign, openSheet)}
                        live={!!session}
                        version={characterReload + reloadKey}
                        onUnsaved={setSheetUnsaved}
                        onClose={() => showSheet(null)}
                    />
                )}
            </div>
        </div>
    );
}
