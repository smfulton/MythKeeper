import DieGlyph from "./DieGlyph";
import { d20Highlight } from "./highlight";
import type { DiceRoll, RollTerm } from "../../types/live";

/** One part of a roll: its dice drawn, or a modifier. {@code size}: of a die, in pixels. */
export function Term({ term, first, size }: { term: RollTerm; first: boolean; size?: number }) {
    const sign = term.sign < 0 ? "−" : first ? "" : "+";
    if (term.type === "number") {
        return (
            <span className="text-sm font-medium text-zinc-600 dark:text-zinc-300">
                {sign && <span className="mx-0.5">{sign}</span>}{term.value}
            </span>
        );
    }
    return (
        <span className="flex flex-wrap items-center gap-0.5">
            {sign && <span className="mx-0.5 text-sm text-zinc-500">{sign}</span>}
            {term.dice?.map((die, index) => (
                <DieGlyph
                    key={index}
                    sides={term.sides ?? 0}
                    value={die.value}
                    size={size}
                    kept={die.kept}
                    highlight={term.sides === 20 && die.kept ? (die.value === 20 ? "crit" : die.value === 1 ? "fumble" : null) : null}
                />
            ))}
        </span>
    );
}

/** One roll: its dice drawn, its modifiers, and the total. */
export default function RollView({ roll }: { roll: DiceRoll }) {

    const highlight = d20Highlight(roll);
    const totalTone = highlight === "crit"
        ? "text-emerald-600 dark:text-emerald-400"
        : highlight === "fumble"
            ? "text-red-600 dark:text-red-400"
            : "text-zinc-900 dark:text-zinc-100";

    return (
        <div className="rounded-md bg-zinc-100/80 px-2 py-1.5 dark:bg-zinc-800/60" title={roll.breakdown}>
            <div className="flex flex-wrap items-center gap-1">
                {roll.terms.map((term, index) => <Term key={index} term={term} first={index === 0} />)}
                <span className="mx-1 text-zinc-400">=</span>
                <span className={`text-2xl font-bold tabular-nums ${totalTone}`} aria-label={`Total ${roll.total}`}>
                    {roll.total}
                </span>
            </div>
            <div className="mt-0.5 flex items-center gap-2 text-[11px] text-zinc-500">
                <span className="font-mono">{roll.expression}</span>
                {highlight === "crit" && <span className="font-semibold text-emerald-600 dark:text-emerald-400">Natural 20!</span>}
                {highlight === "fumble" && <span className="font-semibold text-red-600 dark:text-red-400">Natural 1</span>}
                {roll.outcome && <span className="font-semibold text-zinc-700 dark:text-zinc-200">{roll.outcome}</span>}
            </div>
        </div>
    );
}

/** An inline roll inside chat text: a small pill with the total; the dice show on hover. */
export function InlineRoll({ roll }: { roll: DiceRoll }) {
    const highlight = d20Highlight(roll);
    const tone = highlight === "crit"
        ? "border-emerald-500 bg-emerald-500/15 text-emerald-700 dark:text-emerald-300"
        : highlight === "fumble"
            ? "border-red-500 bg-red-500/15 text-red-700 dark:text-red-300"
            : "border-indigo-400 bg-indigo-500/10 text-indigo-700 dark:text-indigo-300";
    return (
        <span
            className={`mx-0.5 inline-flex items-baseline gap-1 rounded border px-1.5 font-semibold tabular-nums ${tone}`}
            title={`${roll.breakdown} = ${roll.total}`}
            aria-label={`${roll.expression} rolled ${roll.total}`}
        >
            {roll.total}
            <span className="text-[10px] font-normal opacity-70">{roll.expression}</span>
        </span>
    );
}
