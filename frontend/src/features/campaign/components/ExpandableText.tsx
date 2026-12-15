import { useState } from "react";

interface Props {
    text: string;
    /** Longer text starts collapsed at this many characters. */
    previewLength?: number;
}

/** Plain text that keeps line breaks and collapses behind "Show more" when long. */
export default function ExpandableText({ text, previewLength = 280 }: Props) {

    const [expanded, setExpanded] = useState(false);

    const long = text.length > previewLength;
    const shown = long && !expanded ? `${text.slice(0, previewLength).trimEnd()}…` : text;

    return (
        <div>
            <p className="whitespace-pre-line text-sm text-zinc-600 dark:text-zinc-400">{shown}</p>
            {long && (
                <button
                    onClick={() => setExpanded(value => !value)}
                    className="mt-1 text-xs font-medium text-indigo-600 hover:underline dark:text-indigo-400"
                >
                    {expanded ? "Show less" : "Show more"}
                </button>
            )}
        </div>
    );
}
