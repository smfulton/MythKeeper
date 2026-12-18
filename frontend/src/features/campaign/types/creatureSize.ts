/** The 5th Edition sizes; a fixed list until sheet templates can bring their own. */
export type CreatureSize = "TINY" | "SMALL" | "MEDIUM" | "LARGE" | "HUGE" | "GARGANTUAN";

/** Smallest first. `squares`: how many it usually takes up along each side. */
export const CREATURE_SIZES: { value: CreatureSize; label: string; squares: number }[] = [
    { value: "TINY", label: "Tiny", squares: 0.5 },
    { value: "SMALL", label: "Small", squares: 1 },
    { value: "MEDIUM", label: "Medium", squares: 1 },
    { value: "LARGE", label: "Large", squares: 2 },
    { value: "HUGE", label: "Huge", squares: 3 },
    { value: "GARGANTUAN", label: "Gargantuan", squares: 4 }
];

/** Gargantuan is "20 by 20 feet or larger": the GM picks how large. */
export const GARGANTUAN_SQUARES = [4, 5, 6];

const bySize = new Map(CREATURE_SIZES.map(size => [size.value, size]));

export function sizeLabel(size: CreatureSize): string {
    return bySize.get(size)!.label;
}

export function squaresOf(size: CreatureSize): number {
    return bySize.get(size)!.squares;
}
