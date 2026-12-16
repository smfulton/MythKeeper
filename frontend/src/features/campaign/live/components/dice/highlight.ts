import type { DiceRoll } from "../../types/live";

/** "crit" when a kept d20 shows 20, "fumble" when it shows 1. */
export function d20Highlight(roll: DiceRoll): "crit" | "fumble" | null {
    for (const term of roll.terms) {
        if (term.type === "dice" && term.sides === 20) {
            const kept = term.dice?.filter(die => die.kept) ?? [];
            if (kept.some(die => die.value === 20)) {
                return "crit";
            }
            if (kept.some(die => die.value === 1)) {
                return "fumble";
            }
        }
    }
    return null;
}
