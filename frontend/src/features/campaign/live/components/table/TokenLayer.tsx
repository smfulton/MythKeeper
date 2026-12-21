import { useRef, useState } from "react";

import { GROUP_COLORS, TOKEN_COLORS, type MapTokenResponse, type PlateMode, type TokenMove } from "../../../maps/tokens/token";
import type { MapGrid } from "../../../maps/types/map";
import { sizeLabel } from "../../../types/creatureSize";
import { gridSquares, snapCentre } from "../../utils/grid";
import { plateText } from "../../utils/tabletop";
import TokenFace from "./TokenFace";

interface Props {
    campaignId: string;
    tokens: MapTokenResponse[];
    /** The map's size in pixels. */
    width: number;
    height: number;
    /** The current zoom, so tokens never shrink below a readable size. */
    scale: number;
    selected: Set<string>;
    /** Whether this user may drag the token (GM: unlocked; player: own unlocked token). */
    canMove: (token: MapTokenResponse) => boolean;
    onSelect: (tokenId: string, additive: boolean) => void;
    onMoveEnd: (moves: TokenMove[]) => void;
    /** A token to flash (picked in the panel); the key restarts the flash. */
    pulse: { id: string; key: number } | null;
    /** Sets the tokens' size, and where they land when it snaps. */
    grid: MapGrid | null;
    /** Those whose turn it is: a token, or a group acting together. */
    acting: Set<string>;
    /** Tokens to point out: those of the panel row under the mouse. */
    highlighted: Set<string>;
    /** When names show under the tokens. */
    plates: PlateMode;
}

/** A Small creature takes a whole square, as the rules say, but looks smaller than a Medium one. */
const SMALL_LOOK = 0.75;

/** Smallest a token may look on screen, in pixels. */
const MIN_SCREEN_SIZE = 22;

/** Token diameter in map pixels for one square on a map without a grid. */
function tokenUnit(width: number, height: number): number {
    return Math.max(16, Math.min(width, height) / 14);
}

function describe(token: MapTokenResponse): string {
    const parts = [`${token.code} ${token.name}`];
    if (token.creatureSize !== "MEDIUM") {
        parts.push(sizeLabel(token.creatureSize));
    }
    if (token.hp != null && token.maxHp != null) {
        parts.push(`${token.hp}/${token.maxHp} HP`);
    }
    if (token.health === "DOWN") {
        parts.push("down");
    } else if (token.health === "BLOODIED") {
        parts.push("bloodied");
    }
    parts.push(...token.conditions);
    if (token.hidden) {
        parts.push("hidden from players");
    }
    if (token.locked) {
        parts.push("locked");
    }
    return parts.join(", ");
}

/**
 * The tokens, drawn in map pixels inside the map viewer. Press and drag to move (all selected
 * tokens move together); a press without a drag selects (Shift adds to the selection). The new
 * place shows at once and is saved on drop.
 */
export default function TokenLayer({ campaignId, tokens, width, height, scale, selected, canMove, onSelect, onMoveEnd, pulse, grid, acting, highlighted, plates }: Props) {
    const drag = useRef<{ startX: number; startY: number; ids: string[]; moved: boolean; additive: boolean; tokenId: string } | null>(null);
    const [offset, setOffset] = useState<{ ids: Set<string>; dx: number; dy: number } | null>(null);

    // A little smaller than its squares, so the lines stay visible.
    const unit = grid ? grid.cell * 0.92 : tokenUnit(width, height);

    // Larger ones first, so a smaller token in the same place stays on top.
    const drawn = [...tokens].sort((a, b) => b.size - a.size);

    function onPointerDown(event: React.PointerEvent<HTMLButtonElement>, token: MapTokenResponse) {
        if (event.button !== 0 && event.pointerType === "mouse") {
            return;
        }
        // Keep the map from panning.
        event.stopPropagation();
        event.currentTarget.setPointerCapture(event.pointerId);
        const group = selected.has(token.id) ? tokens.filter(t => selected.has(t.id)) : [token];
        drag.current = {
            startX: event.clientX,
            startY: event.clientY,
            ids: group.filter(canMove).map(t => t.id),
            moved: false,
            additive: event.shiftKey,
            tokenId: token.id
        };
    }

    function onPointerMove(event: React.PointerEvent<HTMLButtonElement>) {
        const current = drag.current;
        if (!current) {
            return;
        }
        event.stopPropagation();
        const dx = (event.clientX - current.startX) / scale;
        const dy = (event.clientY - current.startY) / scale;
        if (!current.moved && Math.hypot(event.clientX - current.startX, event.clientY - current.startY) > 4) {
            current.moved = true;
            if (!selected.has(current.tokenId)) {
                onSelect(current.tokenId, false);
            }
        }
        if (current.moved && current.ids.length > 0) {
            setOffset({ ids: new Set(current.ids), dx, dy });
        }
    }

    function onPointerUp(event: React.PointerEvent<HTMLButtonElement>) {
        const current = drag.current;
        drag.current = null;
        if (!current) {
            return;
        }
        event.stopPropagation();
        if (!current.moved) {
            onSelect(current.tokenId, current.additive);
        } else if (offset && current.ids.length > 0 && event.type !== "pointercancel") {
            const moves = tokens
                .filter(token => offset.ids.has(token.id))
                .map(token => {
                    const place = {
                        x: Math.min(1, Math.max(0, token.x + offset.dx / width)),
                        y: Math.min(1, Math.max(0, token.y + offset.dy / height))
                    };
                    const snapped = grid?.snap && !event.altKey ? snapCentre(place, token.size, grid, { width, height }) : place;
                    return { id: token.id, ...snapped, version: token.version };
                });
            onMoveEnd(moves);
        }
        setOffset(null);
    }

    return (
        <>
            {drawn.map(token => {
                const look = token.creatureSize === "SMALL" ? SMALL_LOOK : 1;
                const diameter = Math.max(unit * (grid ? gridSquares(token.size, grid) : token.size) * look, MIN_SCREEN_SIZE / scale);
                // A player character always says who it is; the setting is for the rest.
                const plate = token.kind === "PC" ? "always" : plates === "never" ? null : plates;
                const moving = offset?.ids.has(token.id);
                const left = token.x * width + (moving ? offset!.dx : 0);
                const top = token.y * height + (moving ? offset!.dy : 0);
                const colors = TOKEN_COLORS[token.kind];
                const isSelected = selected.has(token.id);
                const isActing = acting.has(token.id);
                const groupColor = token.groupColor ? GROUP_COLORS[token.groupColor] : null;
                const isHighlighted = highlighted.has(token.id);
                const down = token.health === "DOWN";
                const movable = canMove(token);

                return (
                    <button
                        key={token.id}
                        type="button"
                        data-token={token.id}
                        tabIndex={-1}
                        aria-label={describe(token) + (isActing ? ", acting now" : "")}
                        title={describe(token)}
                        aria-pressed={isSelected}
                        onPointerDown={event => onPointerDown(event, token)}
                        onPointerMove={onPointerMove}
                        onPointerUp={onPointerUp}
                        onPointerCancel={onPointerUp}
                        className={`group absolute flex items-center justify-center rounded-full font-bold shadow-lg ${movable ? "cursor-move" : "cursor-pointer"}
                            ${moving ? "z-20 opacity-90" : isSelected ? "z-10 hover:z-30" : "hover:z-30"}`}
                        style={{
                            left: left - diameter / 2,
                            top: top - diameter / 2,
                            width: diameter,
                            height: diameter,
                            fontSize: diameter * 0.36,
                            color: colors.text,
                            background: down ? "#52525b" : colors.fill,
                            border: `${Math.max(2, diameter * 0.07)}px ${token.hidden ? "dashed" : "solid"} ${
                                token.health === "BLOODIED" ? "#7f1d1d" : colors.ring}`,
                            opacity: token.hidden ? 0.55 : 1,
                            outline: isSelected || isHighlighted ? `${Math.max(2, 3 / scale)}px solid ${isHighlighted ? "#fde047" : "#a5b4fc"}` : undefined,
                            // A group's colour: a ring outside the border, like a painted base.
                            boxShadow: groupColor ? `0 0 0 ${Math.max(2, diameter * 0.09)}px ${groupColor}` : undefined,
                            outlineOffset: Math.max(1, 2 / scale) + (groupColor ? Math.max(2, diameter * 0.09) : 0),
                            touchAction: "none"
                        }}
                    >
                        {pulse?.id === token.id && (
                            <span
                                key={pulse.key}
                                className="token-pulse pointer-events-none absolute inset-0 rounded-full"
                                style={{ border: `${Math.max(2, 3 / scale)}px solid ${colors.ring}` }}
                            />
                        )}
                        {isActing && (
                            <span
                                className="pointer-events-none absolute rounded-full"
                                style={{ inset: -diameter * 0.2, border: `${Math.max(2, diameter * 0.07)}px solid #fbbf24`, boxShadow: "0 0 8px #fbbf24" }}
                                aria-hidden
                            />
                        )}
                        <TokenFace campaignId={campaignId} token={token} diameter={diameter} scale={scale} />

                        {plate && (
                            <span
                                className={`pointer-events-none absolute left-1/2 top-full -translate-x-1/2 whitespace-nowrap bg-zinc-900/85 font-medium text-white
                                    ${plate === "hover" && !(isSelected && selected.size === 1) ? "opacity-0 group-hover:opacity-100" : ""}`}
                                style={{ fontSize: 11 / scale, marginTop: 3 / scale, padding: `${1 / scale}px ${4 / scale}px`, borderRadius: 4 / scale }}
                                aria-hidden
                            >
                                {plateText(token)}
                            </span>
                        )}
                        {token.health === "BLOODIED" && (
                            <span
                                className="absolute rounded-full bg-red-700 ring-1 ring-white"
                                style={{ width: diameter * 0.22, height: diameter * 0.22, left: -diameter * 0.04, top: -diameter * 0.04 }}
                                aria-hidden
                            />
                        )}
                        {token.locked && (
                            <span
                                className="absolute flex items-center justify-center rounded-full bg-zinc-900 text-white"
                                style={{ width: diameter * 0.3, height: diameter * 0.3, right: -diameter * 0.06, bottom: -diameter * 0.06, fontSize: diameter * 0.18 }}
                                aria-hidden
                            >
                                🔒
                            </span>
                        )}
                        {token.conditions.length > 0 && (
                            <span className="absolute flex gap-[2%]" style={{ top: -diameter * 0.12, right: 0 }} aria-hidden>
                                {token.conditions.slice(0, 4).map(condition => (
                                    <span
                                        key={condition}
                                        className="rounded-full bg-amber-300 ring-1 ring-zinc-900"
                                        style={{ width: diameter * 0.16, height: diameter * 0.16 }}
                                    />
                                ))}
                            </span>
                        )}
                    </button>
                );
            })}
        </>
    );
}
