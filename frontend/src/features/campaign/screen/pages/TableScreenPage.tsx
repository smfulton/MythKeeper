import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useLocation } from "react-router-dom";
import { Maximize, Minimize } from "lucide-react";

import DrawingLayer from "../../live/components/table/DrawingLayer";
import FogLayer from "../../live/components/table/FogLayer";
import GridLayer from "../../live/components/table/GridLayer";
import MapViewer, { type MapViewerHandle } from "../../live/components/table/MapViewer";
import MeasureLayer from "../../live/components/table/MeasureLayer";
import PingLayer from "../../live/components/table/PingLayer";
import TokenLayer from "../../live/components/table/TokenLayer";
import { useScreenSocket } from "../../live/hooks/useLiveSocket";
import type { LiveEvent, LiveMeasure, LiveMessageResponse, LivePing } from "../../live/types/live";
import { newerFog } from "../../live/utils/fog";
import { placeTokens, upsertTokens } from "../../live/utils/tabletop";
import { applyChange } from "../../maps/drawings/drawings";
import type { MapTokenResponse } from "../../maps/tokens/token";
import type { MapImageState } from "../../maps/hooks/useMapImage";
import { usePicture } from "../../pictures/usePicture";
import RollingDice from "../../../dice/RollingDice";
import ScreenCover from "../components/ScreenCover";
import ScreenDice from "../components/ScreenDice";
import ScreenHandout from "../components/ScreenHandout";
import ScreenInvite from "../components/ScreenInvite";
import ScreenInitiative from "../components/ScreenInitiative";
import { useRecentlyMoved, useScreenAwake } from "../hooks/useScreenAwake";
import { getScreenState, isGone, screenAuthorization, screenMapPicture, screenTokenPicture, setScreenCode, type ScreenState } from "../services/screenApi";
import { FADE_MS, MAX_THROWS, REST_MS, THROW_MS, throwDice, type DiceThrow } from "../../../dice/diceThrow";
import { addRolls, rollsOf, rollTime, viewOfTurn, type ScreenRoll, type ScreenViewpoint } from "../utils/screen";

const PING_MS = 2_500;
const MEASURE_MS = 8_000;
/** Between tries while the server can't be reached. */
const RETRY_MS = 5_000;
/** Whoever asked their device for less motion sees the result at once. */
const stillPlease = () => window.matchMedia("(prefers-reduced-motion: reduce)").matches;
const NOBODY: Set<string> = new Set();
const nothing = () => undefined;

/** The live table on a TV or projector, opened with a GM's private link (/screen#CODE). It only shows. */
export default function TableScreenPage() {
    const code = useLocation().hash.slice(1);
    return code
        ? <Screen key={code} code={code} />
        : <main className="fixed inset-0"><ScreenCover title="Table screen" note="Open the link your GM made on the live page." /></main>;
}

function Screen({ code }: { code: string }) {
    const [state, setState] = useState<ScreenState | null>(null);
    const [gone, setGone] = useState(false);
    const [reloadKey, setReloadKey] = useState(0);
    const [rolls, setRolls] = useState<ScreenRoll[]>([]);
    const [throws, setThrows] = useState<DiceThrow[]>([]);
    const place = useRef(0);
    const [pings, setPings] = useState<LivePing[]>([]);
    const [measures, setMeasures] = useState<LiveMeasure[]>([]);
    const [fullscreen, setFullscreen] = useState(false);
    const signalKey = useRef(0);
    const viewer = useRef<MapViewerHandle>(null);
    const frame = useRef<HTMLDivElement>(null);
    const viewpoint = useRef<ScreenViewpoint>(null);
    const moved = useRecentlyMoved();
    useScreenAwake();

    const authorization = useCallback(async () => screenAuthorization(code), [code]);
    const map = state?.map ?? null;
    const mapId = map?.id ?? null;
    const reload = () => setReloadKey(key => key + 1);

    useEffect(() => {
        let cancelled = false;
        let retry: number | undefined;
        setScreenCode(code);
        getScreenState()
            .then(loaded => {
                if (!cancelled) {
                    setState(loaded);
                }
            })
            .catch(error => {
                if (cancelled) {
                    return;
                }
                if (isGone(error)) {
                    setGone(true);
                } else {
                    retry = window.setTimeout(reload, RETRY_MS);
                }
            });
        return () => {
            cancelled = true;
            window.clearTimeout(retry);
        };
    }, [code, reloadKey]);

    const show = useCallback((next: ScreenViewpoint) => {
        viewpoint.current = next;
        if (next) {
            viewer.current?.goTo(next.x, next.y, next.zoom);
        } else {
            viewer.current?.fit();
        }
    }, []);

    function changeTokens(mapId: string | undefined, change: (tokens: MapTokenResponse[]) => MapTokenResponse[]) {
        setState(current => current?.map && current.map.id === mapId ? { ...current, tokens: change(current.tokens) } : current);
    }

    /** First the dice roll, then the results show. */
    function showRolls(message: LiveMessageResponse) {
        const added = rollsOf(message);
        // The next place while another throw is still there, else the middle.
        const thrown = stillPlease() || throws.length >= MAX_THROWS ? null
            : throwDice(message.id, added.map(roll => roll.roll), throws.length === 0 ? 0 : place.current + 1, performance.now(), { skin: message.dice });
        if (thrown) {
            place.current = thrown.place;
            setThrows(current => [...current, thrown]);
            window.setTimeout(() => setThrows(current => current.filter(other => other !== thrown)), THROW_MS + REST_MS + FADE_MS);
        }
        const wait = thrown ? THROW_MS : 0;
        window.setTimeout(() => setRolls(current => addRolls(current, added)), wait);
        for (const roll of added) {
            window.setTimeout(() => setRolls(current => current.filter(shown => shown.key !== roll.key)), wait + rollTime(roll));
        }
    }

    function handleEvent(event: LiveEvent) {
        if (event.type === "MESSAGE" && event.message) {
            showRolls(event.message);
        } else if (event.type === "TOKEN_REMOVED") {
            const removed = new Set(event.removedTokenIds ?? []);
            changeTokens(event.mapId, tokens => tokens.filter(token => !removed.has(token.id)));
        } else if (event.type === "TOKEN_MOVED") {
            changeTokens(event.mapId, tokens => placeTokens(tokens, event.tokens ?? []));
        } else if (event.type === "TOKEN_ADDED" || event.type === "TOKEN_UPDATED") {
            changeTokens(event.mapId, tokens => upsertTokens(tokens, event.tokens ?? []));
        } else if (event.type === "COMBAT_CHANGED" && event.combat) {
            const combat = event.combat;
            // Without a combat here the campaign doesn't use initiative.
            setState(current => current?.combat && current.map?.id === combat.mapId ? { ...current, combat } : current);
        } else if (event.type === "FOG_CHANGED" && event.fog) {
            const fog = event.fog;
            setState(current => current?.map && current.map.id === event.mapId
                ? { ...current, map: { ...current.map, fog: newerFog(current.map.fog, fog) } } : current);
        } else if (event.type === "DRAWINGS_CHANGED" && event.drawings) {
            const change = event.drawings;
            setState(current => {
                if (!current?.map || current.map.id !== event.mapId) {
                    return current;
                }
                const board = applyChange({ drawings: current.drawings, gone: current.goneDrawings ?? {} }, change);
                return { ...current, drawings: board.drawings, goneDrawings: board.gone };
            });
        } else if (event.type === "PING" && event.signal) {
            const ping: LivePing = { ...event.signal, key: ++signalKey.current };
            setPings(current => [...current.slice(-19), ping]);
            window.setTimeout(() => setPings(current => current.filter(p => p.key !== ping.key)), PING_MS);
        } else if (event.type === "MEASURE" && event.signal?.shape) {
            const { shape, toX = 0, toY = 0 } = event.signal;
            const measure: LiveMeasure = { ...event.signal, shape, toX, toY, key: ++signalKey.current };
            setMeasures(current => [...current.filter(m => m.username !== measure.username), measure]);
            window.setTimeout(() => setMeasures(current => current.filter(m => m.key !== measure.key)), MEASURE_MS);
        } else if (event.type === "VIEW" && event.signal) {
            if (event.signal.mapId === map?.id) {
                show({ x: event.signal.x, y: event.signal.y, zoom: event.signal.zoom ?? 1 });
            }
        } else {
            // Another map, a session that started or ended, or the GM's switches.
            reload();
        }
    }

    // Cut off: perhaps the link was switched off, which only asking tells.
    const connection = useScreenSocket(authorization, handleEvent, reload, reload, !gone);

    const tokens = state?.tokens ?? [];
    const combat = state?.combat ?? null;
    const acting = combat && combat.round > 0 ? tokens.find(token => token.id === combat.turnTokenId) : undefined;
    const fighting = !!combat && combat.round > 0;
    const picture = usePicture(useMemo(() => screenMapPicture(mapId), [mapId]));
    const image: MapImageState = picture ? { status: "ready", url: picture } : { status: "loading" };

    // Another map opens whole.
    useEffect(() => {
        viewpoint.current = null;
    }, [mapId]);

    // Follow whose turn it is, also when they move; after the fight the whole map again.
    const followTurn = state?.followTurn ?? false;
    const actingId = acting?.id;
    const actingX = acting?.x;
    const actingY = acting?.y;
    useEffect(() => {
        if (followTurn && actingId != null && actingX != null && actingY != null) {
            show(viewOfTurn(viewpoint.current, { x: actingX, y: actingY }));
        }
    }, [followTurn, actingId, actingX, actingY, mapId, show]);
    useEffect(() => {
        if (!fighting || !followTurn) {
            show(null);
        }
    }, [fighting, followTurn, show]);

    // The viewer keeps its place when its size changes; here it should keep what it shows.
    useEffect(() => {
        const element = frame.current;
        if (!element) {
            return;
        }
        const observer = new ResizeObserver(() => show(viewpoint.current));
        observer.observe(element);
        return () => observer.disconnect();
    }, [mapId, show]);

    useEffect(() => {
        const onChange = () => setFullscreen(document.fullscreenElement != null);
        document.addEventListener("fullscreenchange", onChange);
        return () => document.removeEventListener("fullscreenchange", onChange);
    }, []);

    useEffect(() => {
        document.title = state ? `${state.campaignName} · Table screen` : "Table screen";
    }, [state]);

    const cover = gone ? { title: "This link doesn't work any more", note: "Ask your GM for a new one." }
        : !state ? { title: "Table screen", note: connection === "disconnected" ? "Can't reach the server. Trying again…" : "Connecting…" }
            : state.curtain ? { title: state.campaignName }
                : !state.live ? { title: state.campaignName, note: "No session is running right now." }
                    : !map && !state.handout ? { title: state.campaignName }
                        : null;

    return (
        // Always dark, whatever this browser's theme is.
        <main className={`dark fixed inset-0 flex overflow-hidden bg-black text-zinc-100 ${moved ? "" : "cursor-none [&_*]:cursor-none!"}`}>
            <div ref={frame} className="relative min-w-0 flex-1">
                {map && (
                    <MapViewer
                        key={map.id}
                        ref={viewer}
                        image={image}
                        width={map.width}
                        height={map.height}
                        name={map.name}
                        bare
                        overlay={scale => (
                            // Nothing here can be pressed: dragging moves the map, over tokens too.
                            <div className="pointer-events-none">
                                {map.fog.enabled && <FogLayer fog={map.fog} width={map.width} height={map.height} seeThrough={false} />}
                                {map.grid?.visible && <GridLayer grid={map.grid} width={map.width} height={map.height} scale={scale} />}
                                <DrawingLayer drawings={state?.drawings ?? []} width={map.width} height={map.height} />
                                <TokenLayer
                                    pictureOf={screenTokenPicture}
                                    tokens={tokens}
                                    width={map.width}
                                    height={map.height}
                                    scale={scale}
                                    selected={NOBODY}
                                    canMove={() => false}
                                    onSelect={nothing}
                                    onMoveEnd={nothing}
                                    pulse={null}
                                    grid={map.grid}
                                    acting={acting ? new Set([acting.id]) : NOBODY}
                                    highlighted={NOBODY}
                                    plates="always"
                                />
                                {map.grid && (
                                    <MeasureLayer
                                        grid={map.grid}
                                        width={map.width}
                                        height={map.height}
                                        scale={scale}
                                        tool={null}
                                        shared={measures.filter(measure => measure.mapId === map.id)}
                                        onMeasure={nothing}
                                    />
                                )}
                                <PingLayer pings={pings.filter(ping => ping.mapId === map.id)} width={map.width} height={map.height} scale={scale} />
                            </div>
                        )}
                    />
                )}
                {state?.handout && <ScreenHandout handout={state.handout} />}
                {state?.dice && <RollingDice throws={throws} className="absolute inset-0 z-40" />}
                {state?.dice && <ScreenDice rolls={rolls} />}
            </div>
            {state?.initiative && combat && tokens.some(token => token.initiative != null) && <ScreenInitiative tokens={tokens} combat={combat} />}

            {cover && <ScreenCover {...cover} />}
            {state?.inviteCode && !gone && <ScreenInvite campaignName={state.campaignName} code={state.inviteCode} />}

            {state && !gone && connection === "disconnected" && (
                <p role="status" className="absolute left-1/2 top-3 z-60 -translate-x-1/2 rounded-full bg-amber-400 px-4 py-1 font-medium text-amber-950">Reconnecting…</p>
            )}
            {document.fullscreenEnabled && (
                <button
                    type="button"
                    onClick={() => void (fullscreen ? document.exitFullscreen() : document.documentElement.requestFullscreen())}
                    className={`absolute left-3 top-3 z-60 flex items-center gap-2 rounded-lg bg-black/70 px-3 py-2 text-sm text-white transition-opacity hover:bg-black focus-visible:opacity-100 ${moved ? "" : "opacity-0"}`}
                >
                    {fullscreen ? <Minimize size={18} /> : <Maximize size={18} />} {fullscreen ? "Leave full screen" : "Full screen"}
                </button>
            )}
        </main>
    );
}
