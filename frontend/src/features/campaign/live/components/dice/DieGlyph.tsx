interface Props {
    sides: number;
    value: number;
    /** Dropped dice (advantage, 4d6kh3) are faded and struck through. */
    kept?: boolean;
    /** "crit" or "fumble" colours the die; only used for d20s. */
    highlight?: "crit" | "fumble" | null;
    size?: number;
}

/** The outline of each standard die, in a 40 × 40 box. */
const SHAPES: Record<number, string> = {
    4: "20,3 37,35 3,35",
    8: "20,2 38,20 20,38 2,20",
    10: "20,2 37,17 20,38 3,17",
    12: "20,3 37.1,15.4 30.6,35.6 9.4,35.6 2.9,15.4",
    20: "20,2 36,11 36,29 20,38 4,29 4,11",
    100: "20,2 37,17 20,38 3,17"
};

const TONES = {
    normal: "fill-indigo-500/15 stroke-indigo-500 dark:fill-indigo-400/15 dark:stroke-indigo-400",
    crit: "fill-emerald-500/25 stroke-emerald-500",
    fumble: "fill-red-500/20 stroke-red-500"
};

/** One die drawn in its own shape with its value inside. */
export default function DieGlyph({ sides, value, kept = true, highlight = null, size = 34 }: Props) {

    const tone = TONES[highlight ?? "normal"];
    const digits = String(value).length;
    const fontSize = digits >= 3 ? 11 : digits === 2 ? 14 : 16;
    // Triangles have their middle lower down.
    const textY = sides === 4 ? 27 : 21;

    let outline;
    if (sides === 6) {
        outline = <rect x="4" y="4" width="32" height="32" rx="5" strokeWidth="2" className={tone} />;
    } else if (SHAPES[sides]) {
        outline = <polygon points={SHAPES[sides]} strokeWidth="2" strokeLinejoin="round" className={tone} />;
    } else {
        // d2 (a coin) and unusual dice: a circle.
        outline = <circle cx="20" cy="20" r="17" strokeWidth="2" className={tone} />;
    }

    return (
        <svg
            viewBox="0 0 40 40"
            width={size}
            height={size}
            role="img"
            aria-label={`d${sides}: ${value}${kept ? "" : " (dropped)"}${highlight === "crit" ? " (critical)" : highlight === "fumble" ? " (fumble)" : ""}`}
            className={`dice-pop shrink-0 ${kept ? "" : "opacity-35"}`}
        >
            <title>{`d${sides}`}</title>
            {outline}
            <text
                x="20"
                y={textY}
                textAnchor="middle"
                dominantBaseline="middle"
                fontSize={fontSize}
                fontWeight="700"
                className="fill-zinc-900 dark:fill-zinc-100"
                textDecoration={kept ? undefined : "line-through"}
            >
                {value}
            </text>
            {sides === 100 && (
                <text x="20" y="31" textAnchor="middle" fontSize="7" className="fill-zinc-500">%</text>
            )}
        </svg>
    );
}
