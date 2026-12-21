import { Link } from "react-router-dom";

const PARTS = [
    ["terms", "Terms"],
    ["privacy", "Privacy"],
    ["cookies", "Cookies"],
    ["credits", "Credits"]
] as const;

/** The legal pages, as a line of small links for the foot of a page. */
export default function LegalLinks({ className = "" }: { className?: string }) {
    return (
        <nav aria-label="Legal" className={`flex flex-wrap gap-x-3 gap-y-1 text-xs text-zinc-500 ${className}`}>
            {PARTS.map(([id, label]) => (
                <Link key={id} to={`/legal#${id}`} className="hover:text-zinc-700 hover:underline dark:hover:text-zinc-300">
                    {label}
                </Link>
            ))}
        </nav>
    );
}
