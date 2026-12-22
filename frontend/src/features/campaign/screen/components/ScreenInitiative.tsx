import { useEffect, useRef } from "react";

import { TOKEN_COLORS, type CombatResponse, type MapTokenResponse } from "../../maps/tokens/token";
import { turnOrder } from "../../live/utils/initiative";

interface Props {
    tokens: MapTokenResponse[];
    combat: CombatResponse;
}

/** Who acts when, large enough to read from across the room. Scrolls by itself to who acts now. */
export default function ScreenInitiative({ tokens, combat }: Props) {
    const order = turnOrder(tokens);
    const running = combat.round > 0;
    const acting = order.findIndex(token => token.id === combat.turnTokenId);
    const next = running && acting >= 0 && order.length > 1 ? order[(acting + 1) % order.length].id : null;
    const current = useRef<HTMLLIElement>(null);

    useEffect(() => {
        current.current?.scrollIntoView({ block: "center", behavior: "smooth" });
    }, [combat.turnTokenId]);

    return (
        <aside aria-label="Initiative" className="flex w-[24vw] min-w-56 max-w-md shrink-0 flex-col border-l border-zinc-800 bg-zinc-950 p-[1vw]">
            <div className="flex items-baseline justify-between gap-2 px-1 pb-[1vh]">
                <h2 className="text-[clamp(1rem,1.5vw,2rem)] font-semibold text-zinc-300">Initiative</h2>
                {running && <span className="text-[clamp(1rem,1.5vw,2rem)] font-semibold text-amber-300">Round {combat.round}</span>}
            </div>
            {running && acting < 0 && (
                <p className="mb-[1vh] rounded-lg bg-zinc-800 px-3 py-2 text-[clamp(0.9rem,1.3vw,1.6rem)] text-zinc-200">The GM is acting…</p>
            )}
            {/* The padding leaves room for the acting row's ring. */}
            <ol className="min-h-0 flex-1 space-y-[0.8vh] overflow-hidden p-1">
                {order.map(token => {
                    const isActing = running && token.id === combat.turnTokenId;
                    const down = token.health === "DOWN";
                    return (
                        <li
                            key={token.id}
                            ref={isActing ? current : undefined}
                            aria-current={isActing ? "true" : undefined}
                            className={`flex items-center gap-[0.7vw] rounded-lg px-[0.8vw] py-[0.9vh] text-[clamp(1rem,1.6vw,2.2rem)] leading-tight transition-colors ${isActing
                                ? "bg-amber-400 font-bold text-zinc-950 ring-2 ring-amber-200"
                                : "bg-zinc-900 text-zinc-100"} ${down ? "opacity-50" : ""}`}
                        >
                            <span className="w-[2.2em] shrink-0 text-center tabular-nums">{token.initiative}</span>
                            <span
                                aria-hidden
                                className="size-[0.8em] shrink-0 rounded-full ring-1 ring-black/40"
                                style={{ background: down ? "#52525b" : TOKEN_COLORS[token.kind].fill }}
                            />
                            <span className="min-w-0 flex-1">
                                <span className={`block truncate ${down ? "line-through" : ""}`}>{token.name}</span>
                                {(token.health === "BLOODIED" || token.conditions.length > 0) && (
                                    <span className={`block text-[0.6em] font-normal ${isActing ? "text-zinc-800" : "text-amber-300"}`}>
                                        {token.health === "BLOODIED" && <span className="mr-[0.5em] rounded bg-red-700 px-[0.4em] font-semibold text-white">Bloodied</span>}
                                        {token.conditions.join(", ")}
                                    </span>
                                )}
                            </span>
                            {token.id === next && <span className="shrink-0 text-[0.6em] font-semibold uppercase text-zinc-400">Next</span>}
                        </li>
                    );
                })}
            </ol>
        </aside>
    );
}
