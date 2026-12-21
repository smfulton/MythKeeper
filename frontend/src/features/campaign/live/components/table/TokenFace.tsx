import { TOKEN_COLORS, type MapTokenResponse } from "../../../maps/tokens/token";
import { tokenPicture } from "../../../pictures/pictureApi";
import { usePicture } from "../../../pictures/usePicture";
import { initials, plateText } from "../../utils/tabletop";

interface Props {
    campaignId: string;
    token: MapTokenResponse;
    /** In map pixels. */
    diameter: number;
    /** The current zoom, so the code stays readable on a small token. */
    scale: number;
    /** The pill under it says the name ("Nyx", "E1 · Darkling"), not only the code. */
    named: boolean;
}

/** Smallest the code may look on screen over a picture, in pixels. */
const MIN_CODE_SIZE = 9;

/**
 * What a token shows: inside its border its picture, or else its code (a character its initials), and on a pill
 * in its kind's colour at the bottom edge its name ("Nyx", "E1 · Darkling") or, with names off, its code over a
 * picture. A token that is down is grey and crossed out; one that is bloodied gets a red edge.
 */
export default function TokenFace({ campaignId, token, diameter, scale, named }: Props) {
    const url = usePicture(tokenPicture(campaignId, token));
    const down = token.health === "DOWN";
    const pill = named || url ? (
        <span
            className={`pointer-events-none absolute left-1/2 -translate-x-1/2 whitespace-nowrap rounded-full leading-none ring-1 ring-black/40 ${down ? "line-through" : ""}`}
            style={{
                bottom: -diameter * 0.12,
                padding: "0.15em 0.4em",
                fontSize: Math.max(diameter * 0.24, MIN_CODE_SIZE / scale),
                background: down ? "#52525b" : TOKEN_COLORS[token.kind].fill
            }}
        >
            {named ? plateText(token) : token.code}
        </span>
    ) : null;

    if (!url) {
        return (
            <>
                <span className={down ? "line-through" : ""}>{token.kind === "PC" && named ? initials(token.name) : token.code}</span>
                {pill}
            </>
        );
    }

    return (
        <>
            <span className="pointer-events-none absolute inset-0 overflow-hidden rounded-full" aria-hidden>
                <img
                    src={url}
                    alt=""
                    draggable={false}
                    className="size-full object-cover"
                    style={down ? { filter: "grayscale(1) brightness(0.6)" } : undefined}
                />
                {token.health === "BLOODIED" && (
                    <span className="absolute inset-0 rounded-full" style={{ boxShadow: `inset 0 0 ${diameter * 0.18}px ${diameter * 0.08}px rgba(185, 28, 28, 0.75)` }} />
                )}
                {down && (
                    <svg viewBox="0 0 10 10" className="absolute inset-0 size-full" stroke="rgba(255, 255, 255, 0.75)" strokeWidth={0.7} strokeLinecap="round">
                        <path d="M2.5 2.5l5 5M7.5 2.5l-5 5" />
                    </svg>
                )}
            </span>
            {pill}
        </>
    );
}
