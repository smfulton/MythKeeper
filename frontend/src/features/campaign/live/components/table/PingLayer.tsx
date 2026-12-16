import type { LivePing } from "../../types/live";

interface Props {
    pings: LivePing[];
    width: number;
    height: number;
    /** The current zoom: ripples keep the same size on screen at any zoom. */
    scale: number;
}

/** A steady colour per person, so a table can tell whose ping is whose. */
const PING_COLORS = ["#f59e0b", "#22c55e", "#3b82f6", "#ec4899", "#a855f7", "#14b8a6", "#f97316", "#eab308"];

function colorFor(username: string): string {
    let hash = 0;
    for (const char of username) {
        hash = (hash * 31 + char.charCodeAt(0)) | 0;
    }
    return PING_COLORS[Math.abs(hash) % PING_COLORS.length];
}

/** Ripples where someone pinged, with their name; each fades by itself. */
export default function PingLayer({ pings, width, height, scale }: Props) {
    const size = 64 / scale;
    return (
        <>
            {pings.map(ping => {
                const color = colorFor(ping.username);
                return (
                    <div
                        key={ping.key}
                        className="pointer-events-none absolute"
                        style={{ left: ping.x * width, top: ping.y * height, width: 0, height: 0, zIndex: 30 }}
                        aria-hidden
                    >
                        {[0, 1].map(ring => (
                            <span
                                key={ring}
                                className="ping-ripple absolute rounded-full"
                                style={{
                                    left: -size / 2,
                                    top: -size / 2,
                                    width: size,
                                    height: size,
                                    border: `${3 / scale}px solid ${color}`,
                                    animationDelay: `${ring * 0.35}s`
                                }}
                            />
                        ))}
                        <span
                            className="absolute rounded-full"
                            style={{ left: -5 / scale, top: -5 / scale, width: 10 / scale, height: 10 / scale, background: color }}
                        />
                        <span
                            className="ping-label absolute whitespace-nowrap rounded px-1.5 py-0.5 font-medium text-white shadow"
                            style={{ left: 10 / scale, top: -28 / scale, fontSize: 12 / scale, background: color }}
                        >
                            {ping.name}
                        </span>
                    </div>
                );
            })}
        </>
    );
}
