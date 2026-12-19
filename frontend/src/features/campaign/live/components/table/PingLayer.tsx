import type { LivePing } from "../../types/live";
import { pingColor } from "../../utils/tabletop";

interface Props {
    pings: LivePing[];
    width: number;
    height: number;
    /** The current zoom: ripples keep the same size on screen at any zoom. */
    scale: number;
}

/** Ripples where someone pinged, with their name; each fades by itself. */
export default function PingLayer({ pings, width, height, scale }: Props) {
    const size = 64 / scale;
    return (
        <>
            {pings.map(ping => {
                const color = pingColor(ping.username);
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
                            {ping.name}{ping.gmOnly && " (only GMs see this)"}
                        </span>
                    </div>
                );
            })}
        </>
    );
}
