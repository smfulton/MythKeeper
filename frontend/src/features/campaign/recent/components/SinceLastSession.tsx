import { useEffect, useState } from "react";
import { ChevronDown, ChevronUp } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import type { SearchResultKind } from "../../search/types/search";
import { getRecentChanges } from "../services/recentApi";
import type { RecentChanges, RecentRange } from "../types/recent";
import { canOpen, changeDetail, groupChanges, sinceFor } from "../utils/recent";

interface Props {
    campaignId: string;
    /** Changes when something in the campaign changed. */
    version: string;
    onOpen: (kind: SearchResultKind, id: string) => void;
}

const RANGES: { value: RecentRange; label: string }[] = [
    { value: "session", label: "Since last session" },
    { value: "week", label: "Last 7 days" },
    { value: "month", label: "Last 30 days" }
];

/** Collapsed, the panel shows this many. */
const FIRST = 8;

/** What changed since the campaign was last played, as the reader may see it: to read before playing. */
export default function SinceLastSession({ campaignId, version, onOpen }: Props) {
    const [range, setRange] = useState<RecentRange>("session");
    const [data, setData] = useState<RecentChanges | null>(null);
    const [error, setError] = useState("");
    const [expanded, setExpanded] = useState(false);

    useEffect(() => {
        let cancelled = false;
        getRecentChanges(campaignId, sinceFor(range, new Date()))
            .then(answer => {
                if (!cancelled) {
                    setData(answer);
                    setError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load what changed."));
                }
            });
        return () => {
            cancelled = true;
        };
    }, [campaignId, range, version]);

    const since = data ? new Date(data.since).toLocaleString(undefined, { dateStyle: "medium", timeStyle: "short" }) : "";
    const shown = data ? (expanded ? data.changes : data.changes.slice(0, FIRST)) : [];

    return (
        <div className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950">
            <div className="flex flex-wrap items-center justify-between gap-2">
                <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">What's new</h2>
                <select
                    className="rounded-md border border-zinc-300 bg-white px-2 py-1 text-sm text-zinc-900 dark:scheme-dark dark:border-zinc-700 dark:bg-zinc-950 dark:text-zinc-100"
                    aria-label="Since when"
                    value={range}
                    onChange={event => {
                        setRange(event.target.value as RecentRange);
                        setExpanded(false);
                    }}
                >
                    {RANGES.map(option => <option key={option.value} value={option.value}>{option.label}</option>)}
                </select>
            </div>
            {data && (
                <p className="mb-3 text-sm text-zinc-500">
                    {data.lastSession
                        ? <>Since{" "}
                            <button type="button" className="text-indigo-600 hover:underline dark:text-indigo-400"
                                onClick={() => onOpen("SESSION", data.lastSession!.id)}>
                                {data.lastSession.number !== null ? `session ${data.lastSession.number}: ` : ""}{data.lastSession.title}
                            </button>{" "}
                            ended, {since}.</>
                        : <>Since {since}.</>}
                </p>
            )}

            {error && <p className="text-sm text-red-600 dark:text-red-400">{error}</p>}
            {!data ? (!error && <p className="text-sm text-zinc-500">Loading…</p>)
                : data.changes.length === 0 ? <p className="text-sm text-zinc-500">Nothing has changed since then.</p>
                : (
                    <div className="space-y-3 text-sm">
                        {groupChanges(shown).map(group => (
                            <div key={group.label}>
                                <h3 className="text-xs font-semibold uppercase tracking-wide text-zinc-500">{group.label}</h3>
                                <ul className="mt-1 space-y-1">
                                    {group.changes.map((change, index) => {
                                        const detail = changeDetail(change);
                                        return (
                                            <li key={`${change.kind}-${change.id ?? index}-${change.at}`} className="flex flex-wrap items-baseline gap-x-2">
                                                <span className={`rounded px-1.5 text-xs ${change.isNew
                                                    ? "bg-emerald-100 text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300"
                                                    : "bg-zinc-100 text-zinc-600 dark:bg-zinc-800 dark:text-zinc-400"}`}>
                                                    {change.isNew ? "new" : "changed"}
                                                </span>
                                                {canOpen(change) ? (
                                                    <button type="button" className="text-left text-zinc-900 hover:text-indigo-600 hover:underline dark:text-zinc-100 dark:hover:text-indigo-400"
                                                        onClick={() => onOpen(change.kind, change.id)}>
                                                        {change.title}
                                                    </button>
                                                ) : <span className="text-zinc-900 dark:text-zinc-100">{change.title}</span>}
                                                {detail && <span className="text-zinc-500">{detail}</span>}
                                            </li>
                                        );
                                    })}
                                </ul>
                            </div>
                        ))}
                        {(data.changes.length > FIRST || data.more) && (
                            <div className="flex flex-wrap items-center gap-3">
                                {data.changes.length > FIRST && (
                                    <button type="button" className="flex items-center gap-1 text-indigo-600 hover:text-indigo-500 dark:text-indigo-400"
                                        onClick={() => setExpanded(!expanded)}>
                                        {expanded ? <><ChevronUp size={16} /> Show less</> : <><ChevronDown size={16} /> Show all {data.changes.length}</>}
                                    </button>
                                )}
                                {data.more && expanded && <span className="text-zinc-500">Only the newest {data.changes.length} are listed.</span>}
                            </div>
                        )}
                    </div>
                )}
        </div>
    );
}
