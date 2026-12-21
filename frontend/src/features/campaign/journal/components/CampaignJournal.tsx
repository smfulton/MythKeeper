import { useEffect, useState } from "react";
import { Lock, Pencil, Plus, Trash2, Users } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import { formBox, iconButton, inputClass, plainButton, primaryButton, textButton } from "../../loot/components/lootStyles";
import { getSessions } from "../../sessions/services/sessionApi";
import type { GameSessionResponse } from "../../sessions/types/session";
import { createJournalEntry, deleteJournalEntry, getJournal, updateJournalEntry } from "../services/journalApi";
import type { JournalEntry, JournalEntryRequest, JournalFilter } from "../types/journal";
import { filterEntries, preview, upsert } from "../utils/journal";

interface Props {
    campaignId: string;
    /** Changes when shared entries or the members changed. */
    version: string;
}

const FILTERS: { value: JournalFilter; label: string }[] = [
    { value: "all", label: "All" },
    { value: "mine", label: "Mine" },
    { value: "table", label: "The table's" }
];

/** Members' journals on the campaign page: everyone's own notes, private or shared with the table. */
export default function CampaignJournal({ campaignId, version }: Props) {
    const [entries, setEntries] = useState<JournalEntry[] | null>(null);
    const [error, setError] = useState("");
    const [filter, setFilter] = useState<JournalFilter>("all");
    /** "new", an entry's id, or null. */
    const [editing, setEditing] = useState<string | null>(null);
    const [open, setOpen] = useState<string[]>([]);

    useEffect(() => {
        let cancelled = false;
        getJournal(campaignId)
            .then(answer => {
                if (!cancelled) {
                    setEntries(answer);
                    setError("");
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load the journal."));
                }
            });
        return () => {
            cancelled = true;
        };
    }, [campaignId, version]);

    async function save(request: JournalEntryRequest, entryId: string | null) {
        const saved = entryId === null
            ? await createJournalEntry(campaignId, request)
            : await updateJournalEntry(campaignId, entryId, request);
        setEntries(current => upsert(current ?? [], saved));
        setEditing(null);
    }

    async function remove(entry: JournalEntry) {
        if (!window.confirm(`Delete "${entry.title}"? This can't be undone.`)) {
            return;
        }
        try {
            await deleteJournalEntry(campaignId, entry.id);
            setEntries(current => (current ?? []).filter(other => other.id !== entry.id));
        } catch (err) {
            setError(getErrorMessage(err, "Could not delete it."));
        }
    }

    const shown = entries ? filterEntries(entries, filter) : [];

    return (
        <div className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950">
            <div className="flex flex-wrap items-center justify-between gap-2">
                <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Journals</h2>
                <div className="flex gap-1 text-sm" role="group" aria-label="Show">
                    {FILTERS.map(option => (
                        <button
                            key={option.value}
                            type="button"
                            aria-pressed={filter === option.value}
                            className={`rounded-md px-2 py-1 ${filter === option.value
                                ? "bg-indigo-100 text-indigo-700 dark:bg-indigo-950 dark:text-indigo-300"
                                : "text-zinc-600 hover:bg-zinc-100 dark:text-zinc-400 dark:hover:bg-zinc-800"}`}
                            onClick={() => setFilter(option.value)}
                        >
                            {option.label}
                        </button>
                    ))}
                </div>
            </div>
            <p className="mb-4 text-sm text-zinc-500">
                Your own notes between sessions. Private entries are yours alone, GMs included; shared ones the whole table reads.
            </p>

            {error && <p className="mb-3 text-sm text-red-600 dark:text-red-400">{error}</p>}
            <div className="space-y-3 text-sm">
                {editing === "new" ? (
                    <EntryForm campaignId={campaignId} entry={null} onSave={request => save(request, null)} onClose={() => setEditing(null)} />
                ) : (
                    <button type="button" className={textButton} onClick={() => setEditing("new")}>
                        <Plus size={16} /> Write an entry
                    </button>
                )}

                {!entries ? (!error && <p className="text-zinc-500">Loading…</p>)
                    : shown.length === 0 ? (
                        <p className="text-zinc-500">{filter === "table" ? "Nobody has shared an entry yet." : "No entries yet."}</p>
                    ) : (
                        <ul className="space-y-3">
                            {shown.map(entry => editing === entry.id ? (
                                <li key={entry.id}>
                                    <EntryForm campaignId={campaignId} entry={entry}
                                        onSave={request => save(request, entry.id)} onClose={() => setEditing(null)} />
                                </li>
                            ) : (
                                <EntryCard
                                    key={entry.id}
                                    entry={entry}
                                    open={open.includes(entry.id)}
                                    onToggle={() => setOpen(current => current.includes(entry.id)
                                        ? current.filter(id => id !== entry.id) : [...current, entry.id])}
                                    onEdit={() => setEditing(entry.id)}
                                    onDelete={() => remove(entry)}
                                />
                            ))}
                        </ul>
                    )}
            </div>
        </div>
    );
}

interface CardProps {
    entry: JournalEntry;
    open: boolean;
    onToggle: () => void;
    onEdit: () => void;
    onDelete: () => void;
}

function EntryCard({ entry, open, onToggle, onEdit, onDelete }: CardProps) {
    const folded = preview(entry.body);
    const written = new Date(entry.createdAt).toLocaleDateString(undefined, { dateStyle: "medium" });
    return (
        <li className="rounded-lg border border-zinc-200 p-3 dark:border-zinc-800">
            <div className="flex items-start justify-between gap-2">
                <div>
                    <h3 className="font-medium text-zinc-900 dark:text-zinc-100">{entry.title}</h3>
                    <p className="flex flex-wrap items-center gap-x-1.5 text-xs text-zinc-500">
                        {entry.shared
                            ? <span className="flex items-center gap-1"><Users size={12} /> Shared</span>
                            : <span className="flex items-center gap-1"><Lock size={12} /> Private</span>}
                        <span>· {entry.mine ? "you" : entry.author}, {written}</span>
                        {entry.session && <span>· Session {entry.session.number}: {entry.session.title}</span>}
                    </p>
                </div>
                {entry.mine && (
                    <div className="flex shrink-0">
                        <button type="button" className={iconButton} title="Edit" aria-label={`Edit ${entry.title}`} onClick={onEdit}>
                            <Pencil size={16} />
                        </button>
                        <button type="button" className={iconButton} title="Delete" aria-label={`Delete ${entry.title}`} onClick={onDelete}>
                            <Trash2 size={16} />
                        </button>
                    </div>
                )}
            </div>
            {entry.body && (
                <p className="mt-2 whitespace-pre-wrap text-zinc-700 dark:text-zinc-300">
                    {open || !folded.cut ? entry.body : folded.text}
                </p>
            )}
            {folded.cut && (
                <button type="button" className={`${textButton} mt-1`} onClick={onToggle}>
                    {open ? "Show less" : "Read all"}
                </button>
            )}
        </li>
    );
}

interface FormProps {
    campaignId: string;
    /** Null for a new one. */
    entry: JournalEntry | null;
    onSave: (request: JournalEntryRequest) => Promise<void>;
    onClose: () => void;
}

function EntryForm({ campaignId, entry, onSave, onClose }: FormProps) {
    const [title, setTitle] = useState(entry?.title ?? "");
    const [body, setBody] = useState(entry?.body ?? "");
    const [shared, setShared] = useState(entry?.shared ?? false);
    const [sessionId, setSessionId] = useState(entry?.session?.id ?? "");
    const [sessions, setSessions] = useState<GameSessionResponse[]>([]);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");

    useEffect(() => {
        getSessions(campaignId).then(setSessions).catch(() => setSessions([]));
    }, [campaignId]);

    async function submit(event: React.FormEvent) {
        event.preventDefault();
        setBusy(true);
        setError("");
        try {
            await onSave({ title: title.trim(), body, shared, sessionId: sessionId || null });
        } catch (err) {
            setError(getErrorMessage(err, "Could not save the entry."));
        } finally {
            setBusy(false);
        }
    }

    return (
        <form className={formBox} onSubmit={submit}>
            <input className={`${inputClass} w-full`} placeholder="Title" aria-label="Title" maxLength={150} required
                value={title} onChange={event => setTitle(event.target.value)} />
            <textarea className={`${inputClass} min-h-32 w-full`} placeholder="What happened, what you think, what your character wants…"
                aria-label="Entry" maxLength={50000} value={body} onChange={event => setBody(event.target.value)} />
            <div className="flex flex-wrap items-center gap-3">
                <select className={inputClass} aria-label="Session" value={sessionId} onChange={event => setSessionId(event.target.value)}>
                    <option value="">No session</option>
                    {sessions.map(session => (
                        <option key={session.id} value={session.id}>Session {session.sessionNumber}: {session.title}</option>
                    ))}
                </select>
                <label className="flex items-center gap-1.5 text-zinc-700 dark:text-zinc-300">
                    <input type="checkbox" checked={shared} onChange={event => setShared(event.target.checked)} />
                    Share with the table
                </label>
            </div>
            {error && <p className="text-red-600 dark:text-red-400">{error}</p>}
            <div className="flex gap-2">
                <button type="submit" className={primaryButton} disabled={busy || title.trim() === ""}>{entry ? "Save" : "Add entry"}</button>
                <button type="button" className={plainButton} onClick={onClose}>Cancel</button>
            </div>
        </form>
    );
}
