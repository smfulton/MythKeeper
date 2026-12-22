import { Term } from "../../live/components/dice/RollView";
import type { ScreenRoll } from "../utils/screen";

/** With more dice than this only the numbers show. */
const MAX_DICE = 12;

const TONES = {
    crit: { card: "border-emerald-400 bg-emerald-950/95 shadow-emerald-500/40", total: "text-emerald-300", words: "Natural 20!" },
    fumble: { card: "border-red-500 bg-red-950/95 shadow-red-500/40", total: "text-red-400", words: "Natural 1" }
};

/** The latest rolls, over the bottom of the map. */
export default function ScreenDice({ rolls }: { rolls: ScreenRoll[] }) {
    return (
        <div role="log" aria-label="Rolls" className="pointer-events-none absolute inset-x-0 bottom-[3vh] z-40 flex flex-wrap-reverse items-start justify-center gap-[1vw] px-[1vw]">
            {rolls.map(({ key, who, label, roll, highlight }) => {
                const tone = highlight && TONES[highlight];
                const dice = roll.terms.reduce((sum, term) => sum + (term.dice?.length ?? 0), 0);
                return (
                    <div
                        key={key}
                        className={`${highlight ? "screen-roll-special" : "screen-roll"} max-w-[22vw] min-w-[13vw] rounded-2xl border-2 px-[1.6vw] py-[1.6vh] text-center shadow-2xl ${tone?.card ?? "border-indigo-400 bg-zinc-950/95"}`}
                    >
                        <p className="truncate text-[clamp(1rem,1.6vw,2.2rem)] font-semibold text-zinc-100">{who}</p>
                        {label && <p className="line-clamp-2 text-[clamp(0.85rem,1.1vw,1.5rem)] text-zinc-300">{label}</p>}
                        <p className={`text-[clamp(3rem,5.5vw,7.5rem)] font-black leading-none tabular-nums ${tone?.total ?? "text-white"}`}>{roll.total}</p>
                        {tone && <p className={`text-[clamp(1.1rem,1.9vw,2.6rem)] font-bold ${tone.total}`}>{tone.words}</p>}
                        {roll.outcome && <p className="text-[clamp(1rem,1.5vw,2rem)] font-semibold text-zinc-100">{roll.outcome}</p>}
                        {dice <= MAX_DICE && (
                            <div className="mt-[0.8vh] flex flex-wrap items-center justify-center gap-1">
                                {roll.terms.map((term, index) => <Term key={index} term={term} first={index === 0} size={38} />)}
                            </div>
                        )}
                        <p className="mt-1 truncate font-mono text-[clamp(0.75rem,0.9vw,1.2rem)] text-zinc-400">{roll.expression}</p>
                    </div>
                );
            })}
        </div>
    );
}
