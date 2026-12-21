import { useState } from "react";
import { ChevronDown, ChevronRight, Dices, EyeOff, SkipBack, SkipForward, Swords, X } from "lucide-react";

import { TOKEN_COLORS, type CombatResponse, type MapTokenResponse } from "../../../maps/tokens/token";
import { useStoredFlag } from "../../utils/storage";
import { sameTurn, turnOrder, turns } from "../../utils/initiative";

interface Props {
    tokens: MapTokenResponse[];
    combat: CombatResponse | null;
    isGm: boolean;
    myUsername?: string;
    busy: boolean;
    onPick: (tokenId: string) => void;
    onRoll: (tokenIds: string[], dice: string) => void;
    /** GM: a typed score, or null to take the token out of the order. */
    onSetScore: (tokenId: string, initiative: number | null) => void;
    onStart: () => void;
    onNext: () => void;
    onPrevious: () => void;
    onEnd: () => void;
}

const button = "flex items-center gap-1 rounded border border-zinc-300 px-1.5 py-0.5 text-xs hover:bg-zinc-100 disabled:opacity-40 dark:border-zinc-700 dark:hover:bg-zinc-800";
const primary = "flex items-center gap-1 rounded bg-indigo-600 px-2 py-0.5 text-xs text-white hover:bg-indigo-500 disabled:opacity-50";
const input = "rounded border border-zinc-300 bg-white px-1 py-0.5 text-xs text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100";

/** The GM's editable score; saved on Enter or when leaving the field, empty takes the token out. */
function Score({ token, label, onSave }: { token: MapTokenResponse; label?: string; onSave: (initiative: number | null) => void }) {
    const [value, setValue] = useState(token.initiative?.toString() ?? "");

    function save() {
        const next = value.trim() === "" ? null : Number(value);
        if (next !== null && !Number.isInteger(next)) {
            setValue(token.initiative?.toString() ?? "");
        } else if (next !== token.initiative) {
            onSave(next);
        }
    }

    return (
        <input
            value={value}
            onChange={e => setValue(e.target.value)}
            onClick={e => e.stopPropagation()}
            onBlur={save}
            onKeyDown={e => e.key === "Enter" && e.currentTarget.blur()}
            aria-label={label ?? `Initiative of ${token.name}`}
            className={`${input} w-10 text-center`}
        />
    );
}

/** Initiative and turns on the map on screen: the order, whose turn it is, and the buttons to run it. */
export default function InitiativePanel(props: Props) {
    const { tokens, combat, isGm, myUsername, busy, onPick, onRoll, onSetScore, onStart, onNext, onPrevious, onEnd } = props;
    const [open, setOpen] = useStoredFlag("mk.live.group.initiative", true);
    const [dice, setDice] = useState("");

    const order = turnOrder(tokens);
    const waiting = tokens.filter(token => token.initiative == null);
    const running = !!combat && combat.round > 0;
    const acting = tokens.find(token => token.id === combat?.turnTokenId);
    const myTurn = running && !!acting && acting.ownerUsername != null && acting.ownerUsername === myUsername;
    const mine = waiting.filter(token => token.ownerUsername != null && token.ownerUsername === myUsername);
    const waitingFoes = waiting.filter(token => token.kind !== "PC");
    const canRoll = isGm ? waiting.length > 0 : mine.length > 0;

    function renderToken(token: MapTokenResponse) {
        const isActing = running && token.id === combat.turnTokenId;
        const colors = TOKEN_COLORS[token.kind];
        return (
            <li
                key={token.id}
                aria-current={isActing ? "true" : undefined}
                className={`flex items-center gap-2 rounded px-1 py-0.5 text-sm ${isActing
                    ? "bg-amber-100 ring-1 ring-amber-400 dark:bg-amber-950/60 dark:ring-amber-700"
                    : "hover:bg-zinc-100 dark:hover:bg-zinc-900"}`}
            >
                {isGm
                    ? <Score key={`${token.id}-${token.initiative}`} token={token} onSave={value => onSetScore(token.id, value)} />
                    : <span className="w-8 shrink-0 text-center text-xs tabular-nums text-zinc-500">{token.initiative}</span>}
                <button type="button" onClick={() => onPick(token.id)} title="Show on the map" className="flex min-w-0 flex-1 items-center gap-1.5 text-left">
                    <span
                        className="shrink-0 rounded-full px-1.5 text-[11px] font-bold"
                        style={{ background: token.health === "DOWN" ? "#52525b" : colors.fill, color: colors.text }}
                    >
                        {token.code}
                    </span>
                    <span className={`truncate text-zinc-900 dark:text-zinc-100 ${token.health === "DOWN" ? "line-through opacity-60" : ""}`}>{token.name}</span>
                    {token.hidden && <EyeOff size={12} className="shrink-0 text-zinc-500" aria-label="Hidden from players" />}
                </button>
                {isGm && (
                    <button
                        type="button"
                        onClick={() => onSetScore(token.id, null)}
                        aria-label={`Take ${token.name} out of the order`}
                        title="Take out of the order"
                        className="rounded p-0.5 text-zinc-400 hover:text-red-600"
                    >
                        <X size={12} />
                    </button>
                )}
            </li>
        );
    }

    return (
        <section aria-label="Initiative">
            <button
                type="button"
                onClick={() => setOpen(value => !value)}
                aria-expanded={open}
                className="flex w-full items-center gap-1.5 rounded px-2 py-1.5 text-left text-xs font-semibold uppercase tracking-wide text-zinc-500 hover:bg-zinc-100 dark:hover:bg-zinc-900"
            >
                {open ? <ChevronDown size={14} /> : <ChevronRight size={14} />}
                <Swords size={14} className="text-indigo-500" aria-hidden />
                Initiative
                {running && <span className="ml-auto font-normal normal-case tracking-normal">Round {combat.round}</span>}
            </button>

            {open && (
                <div className="mb-2 space-y-1.5 px-2">
                    {running && (
                        <p className={`text-xs ${myTurn ? "font-semibold text-indigo-600 dark:text-indigo-400" : "text-zinc-500"}`} role="status">
                            {myTurn ? "Your turn!" : acting ? `${acting.groupId != null && order.some(token => token !== acting && sameTurn(token, acting)) ? acting.groupName : acting.name}'s turn` : "The GM is acting…"}
                        </p>
                    )}

                    {order.length > 0 && (
                        <ol className="space-y-0.5">
                            {turns(order).map(run => {
                                if (run.length === 1) {
                                    return renderToken(run[0]);
                                }
                                const first = run[0];
                                const isActing = running && run.some(token => token.id === combat.turnTokenId);
                                const alive = run.filter(token => token.health !== "DOWN").length;
                                const name = first.groupName ?? first.name;
                                return (
                                    <li
                                        key={`group-${first.id}`}
                                        aria-current={isActing ? "true" : undefined}
                                        className={`flex items-center gap-2 rounded px-1 py-0.5 text-sm ${isActing
                                            ? "bg-amber-100 ring-1 ring-amber-400 dark:bg-amber-950/60 dark:ring-amber-700"
                                            : "hover:bg-zinc-100 dark:hover:bg-zinc-900"}`}
                                    >
                                        <Score
                                            key={`${first.id}-${first.initiative}`}
                                            token={first}
                                            label={`Initiative of the group ${name}`}
                                            onSave={value => run.forEach(token => onSetScore(token.id, value))}
                                        />
                                        <button type="button" onClick={() => onPick(first.id)} title="Show on the map: they act together" className="flex min-w-0 flex-1 items-center gap-1.5 text-left">
                                            <span
                                                className="shrink-0 rounded-full px-1.5 text-[11px] font-bold"
                                                style={{ background: alive === 0 ? "#52525b" : TOKEN_COLORS.ENEMY.fill, color: TOKEN_COLORS.ENEMY.text }}
                                            >
                                                ×{run.length}
                                            </span>
                                            <span className={`truncate text-zinc-900 dark:text-zinc-100 ${alive === 0 ? "line-through opacity-60" : ""}`}>
                                                {name} <span className="text-zinc-500">({alive}/{run.length})</span>
                                            </span>
                                            {run.every(token => token.hidden) && <EyeOff size={12} className="shrink-0 text-zinc-500" aria-label="Hidden from players" />}
                                        </button>
                                        <button
                                            type="button"
                                            onClick={() => run.forEach(token => onSetScore(token.id, null))}
                                            aria-label={`Take the group ${name} out of the order`}
                                            title="Take out of the order"
                                            className="rounded p-0.5 text-zinc-400 hover:text-red-600"
                                        >
                                            <X size={12} />
                                        </button>
                                    </li>
                                );
                            })}
                        </ol>
                    )}

                    {order.length === 0 && !canRoll && (
                        <p className="text-xs text-zinc-500">{isGm ? "Put tokens on the map to roll for them." : "Nobody has rolled yet."}</p>
                    )}

                    {canRoll && (
                        <form
                            onSubmit={event => { event.preventDefault(); onRoll((isGm ? waiting : mine).map(token => token.id), dice); }}
                            className="flex flex-wrap items-center gap-1"
                        >
                            <input
                                value={dice}
                                onChange={e => setDice(e.target.value)}
                                maxLength={100}
                                aria-label="Initiative dice"
                                placeholder="Sheet"
                                title="Empty: a character rolls what its sheet says, everyone else 1d20. Or type dice, such as 1d20+3"
                                className={`${input} w-20`}
                            />
                            <button type="submit" disabled={busy} className={button}>
                                <Dices size={13} /> {isGm ? "Roll for everyone left" : "Roll initiative"}
                            </button>
                            {isGm && waitingFoes.length > 0 && waitingFoes.length < waiting.length && (
                                <button type="button" disabled={busy} onClick={() => onRoll(waitingFoes.map(token => token.id), dice)} className={button}>
                                    NPCs and enemies
                                </button>
                            )}
                        </form>
                    )}

                    {(isGm || myTurn) && (
                        <div className="flex flex-wrap items-center gap-1">
                            {isGm && !running && order.length > 0 && (
                                <button type="button" onClick={onStart} disabled={busy} className={primary}><Swords size={13} /> Start combat</button>
                            )}
                            {running && (
                                <button type="button" onClick={onNext} disabled={busy} className={primary}>
                                    <SkipForward size={13} /> {isGm ? "Next turn" : "End turn"}
                                </button>
                            )}
                            {isGm && running && (
                                <button type="button" onClick={onPrevious} disabled={busy} aria-label="Previous turn" title="Back to the previous turn" className={button}>
                                    <SkipBack size={13} />
                                </button>
                            )}
                            {isGm && order.length > 0 && (
                                <button type="button" onClick={onEnd} disabled={busy} title="Clears everyone's initiative" className={`${button} ml-auto`}>
                                    {running ? "End combat" : "Clear"}
                                </button>
                            )}
                        </div>
                    )}
                </div>
            )}
        </section>
    );
}
