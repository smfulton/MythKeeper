import { useMemo } from "react";
import { encode } from "uqr";

/** A text as a QR code. Always dark on white with a white edge: phones need both to read it. */
export default function QrCode({ text, label, className = "" }: { text: string; label: string; className?: string }) {
    const { size, path } = useMemo(() => {
        const code = encode(text, { ecc: "M", border: 3 });
        const squares = code.data.flatMap((row, y) => row.map((dark, x) => dark ? `M${x} ${y}h1v1h-1z` : ""));
        return { size: code.size, path: squares.join("") };
    }, [text]);
    return (
        <svg viewBox={`0 0 ${size} ${size}`} role="img" aria-label={label} shapeRendering="crispEdges" className={`rounded-xl bg-white ${className}`}>
            <path d={path} fill="#000" />
        </svg>
    );
}
