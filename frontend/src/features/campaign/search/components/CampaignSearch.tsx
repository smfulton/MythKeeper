import { useEffect, useState } from "react";
import { Search, X } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import { GmOnlyBadge } from "../../components/GmOnly";
import { LOCATION_TYPE_LABELS, type LocationType } from "../../locations/types/location";
import { QUEST_STATUS_LABELS, type QuestStatus } from "../../quests/types/quest";
import { formatPlayedOn } from "../../sessions/types/session";
import { searchCampaign } from "../services/searchApi";
import {
    MIN_SEARCH_LENGTH,
    SEARCH_KIND_LABELS,
    type SearchResult,
    type SearchResultKind
} from "../types/search";

interface Props {
    campaignId: number;
    /** Called when a result is picked; the workspace scrolls to it. */
    onSelect: (kind: SearchResultKind, id: number) => void;
}

/** Wait this long after the last keystroke before searching. */
const DEBOUNCE_MS = 250;

const kindClass: Record<SearchResultKind, string> = {
    SESSION: "bg-sky-500/15 text-sky-700 dark:text-sky-300",
    QUEST: "bg-indigo-500/15 text-indigo-700 dark:text-indigo-300",
    NPC: "bg-amber-500/15 text-amber-700 dark:text-amber-300",
    LOCATION: "bg-emerald-500/15 text-emerald-700 dark:text-emerald-300",
    CHARACTER: "bg-rose-500/15 text-rose-700 dark:text-rose-300"
};

function formatDetail(result: SearchResult): string | null {
    if (!result.detail) {
        return null;
    }
    switch (result.kind) {
        case "SESSION":
            return formatPlayedOn(result.detail);
        case "QUEST":
            return QUEST_STATUS_LABELS[result.detail as QuestStatus] ?? result.detail;
        case "LOCATION":
            return LOCATION_TYPE_LABELS[result.detail as LocationType] ?? result.detail;
        default:
            return result.detail;
    }
}

/** The snippet with each query word marked, matched case-insensitively. */
function Highlighted({ text, query }: { text: string; query: string }) {
    const words = query.split(/\s+/)
        .map(word => word.replace(/^[-"]+|"+$/g, ""))
        .filter(word => word.length > 0)
        .map(word => word.replace(/[.*+?^${}()|[\]\\]/g, "\\$&"));
    if (words.length === 0) {
        return <>{text}</>;
    }

    const pattern = new RegExp(`(${words.join("|")})`, "gi");
    return (
        <>
            {text.split(pattern).map((part, index) =>
                index % 2 === 1
                    ? <mark key={index} className="rounded bg-amber-300/60 px-0.5 text-inherit dark:bg-amber-500/40">{part}</mark>
                    : <span key={index}>{part}</span>
            )}
        </>
    );
}

/** Search box for one campaign: sessions, quests, NPCs, locations and characters. */
export default function CampaignSearch({ campaignId, onSelect }: Props) {

    const [query, setQuery] = useState("");
    const [results, setResults] = useState<SearchResult[]>([]);
    const [searchedFor, setSearchedFor] = useState("");
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");

    const trimmed = query.trim();
    const active = trimmed.length >= MIN_SEARCH_LENGTH;

    useEffect(() => {
        if (!active) {
            return;
        }

        let cancelled = false;
        const timer = window.setTimeout(() => {
            setLoading(true);
            searchCampaign(campaignId, trimmed)
                .then(data => {
                    if (!cancelled) {
                        setResults(data);
                        setSearchedFor(trimmed);
                        setError("");
                    }
                })
                .catch(err => {
                    if (!cancelled) {
                        setError(getErrorMessage(err, "Search failed."));
                    }
                })
                .finally(() => {
                    if (!cancelled) {
                        setLoading(false);
                    }
                });
        }, DEBOUNCE_MS);

        return () => {
            cancelled = true;
            window.clearTimeout(timer);
        };
    }, [campaignId, trimmed, active]);

    function clear() {
        setQuery("");
        setResults([]);
        setSearchedFor("");
        setError("");
    }

    // Results for an older query stay hidden until the new search answers.
    const current = active && searchedFor === trimmed;

    return (
        <div className="rounded-xl border border-zinc-200 bg-white p-4 shadow-sm dark:border-zinc-800 dark:bg-zinc-950">
            <div className="relative">
                <Search size={18} aria-hidden="true" className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-zinc-400" />
                <input
                    type="search"
                    value={query}
                    maxLength={100}
                    placeholder="Search this campaign: sessions, quests, NPCs, places, characters"
                    aria-label="Search this campaign"
                    onChange={e => setQuery(e.target.value)}
                    onKeyDown={e => e.key === "Escape" && clear()}
                    className="w-full rounded-lg border border-zinc-300 bg-white py-2 pl-10 pr-10 [&::-webkit-search-cancel-button]:appearance-none text-zinc-900 dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100"
                />
                {query && (
                    <button
                        onClick={clear}
                        aria-label="Clear search"
                        className="absolute right-2 top-1/2 -translate-y-1/2 rounded p-1 text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-100"
                    >
                        <X size={16} />
                    </button>
                )}
            </div>

            {trimmed.length > 0 && !active && (
                <p className="mt-2 text-xs text-zinc-500">Type at least {MIN_SEARCH_LENGTH} characters.</p>
            )}

            {active && error && <p className="mt-3 text-sm text-red-500">{error}</p>}

            {active && !error && loading && !current && (
                <p className="mt-3 text-sm text-zinc-500">Searching...</p>
            )}

            {current && !error && (
                results.length === 0 ? (
                    <p className="mt-3 text-sm text-zinc-500">Nothing matches &ldquo;{searchedFor}&rdquo;.</p>
                ) : (
                    <ul className="mt-3 max-h-96 divide-y divide-zinc-200 overflow-y-auto dark:divide-zinc-800" aria-label="Search results">
                        {results.map(result => {
                            const detail = formatDetail(result);
                            return (
                                <li key={`${result.kind}-${result.id}`}>
                                    <button
                                        onClick={() => onSelect(result.kind, result.id)}
                                        className="w-full rounded-md px-2 py-2 text-left hover:bg-zinc-100 dark:hover:bg-zinc-900"
                                    >
                                        <div className="flex flex-wrap items-center gap-2">
                                            <span className={`rounded-full px-2 py-0.5 text-xs font-medium ${kindClass[result.kind]}`}>
                                                {SEARCH_KIND_LABELS[result.kind]}
                                            </span>
                                            <span className="font-medium text-zinc-900 dark:text-zinc-100">
                                                <Highlighted text={result.title} query={searchedFor} />
                                            </span>
                                            {detail && <span className="text-xs text-zinc-500">{detail}</span>}
                                            {result.visibility === "GM_ONLY" && <GmOnlyBadge />}
                                        </div>
                                        {result.snippet && (
                                            <p className="mt-1 text-sm text-zinc-600 dark:text-zinc-400">
                                                <Highlighted text={result.snippet} query={searchedFor} />
                                            </p>
                                        )}
                                    </button>
                                </li>
                            );
                        })}
                    </ul>
                )
            )}
        </div>
    );
}
