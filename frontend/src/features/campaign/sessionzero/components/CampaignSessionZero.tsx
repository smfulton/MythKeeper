import { useEffect, useState } from "react";
import { CheckCircle2, ChevronDown, ChevronUp, Pencil } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import { formBox, inputClass, plainButton, primaryButton, textButton } from "../../loot/components/lootStyles";
import { acceptSessionZero, getSessionZero, writeSessionZero } from "../services/sessionZeroApi";
import type { SessionZero } from "../types/sessionZero";
import { acceptedCount, answerState, needsMyAnswer, SECTIONS } from "../utils/sessionZero";

interface Props {
    campaignId: string;
    canManage: boolean;
    /** Completed or archived: nothing can be written or accepted. */
    readOnly: boolean;
    refreshKey: number;
}

const date = (iso: string) => new Date(iso).toLocaleDateString(undefined, { dateStyle: "medium" });

/** What the table agrees on before play: GMs write it, everyone accepts it. Lines and veils sit beside it. */
export default function CampaignSessionZero({ campaignId, canManage, readOnly, refreshKey }: Props) {
    const [zero, setZero] = useState<SessionZero | null>(null);
    const [error, setError] = useState("");
    const [editing, setEditing] = useState(false);
    const [open, setOpen] = useState<boolean | null>(null);
    const [busy, setBusy] = useState(false);

    useEffect(() => {
        let cancelled = false;
        getSessionZero(campaignId)
            .then(answer => !cancelled && setZero(answer))
            .catch(err => !cancelled && setError(getErrorMessage(err, "Could not load session zero.")));
        return () => {
            cancelled = true;
        };
    }, [campaignId, refreshKey]);

    async function run(action: () => Promise<SessionZero>, failed: string) {
        setBusy(true);
        setError("");
        try {
            setZero(await action());
            return true;
        } catch (err) {
            setError(getErrorMessage(err, failed));
            return false;
        } finally {
            setBusy(false);
        }
    }

    if (!zero) {
        return <Panel>{error ? <p className="text-sm text-red-600 dark:text-red-400">{error}</p> : <p className="text-sm text-zinc-500">Loading…</p>}</Panel>;
    }

    const written = zero.version > 0;
    const mine = answerState(zero.myAcceptedVersion, zero.version);
    const mustAnswer = !canManage && needsMyAnswer(zero);
    // Open by default while I still have to read it, or there is nothing to fold.
    const expanded = editing || (open ?? (mustAnswer || !written));

    return (
        <Panel>
            <div className="flex items-start justify-between gap-2">
                <div>
                    <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Session zero</h2>
                    {written && zero.updatedAt && (
                        <p className="text-xs text-zinc-500">
                            Version {zero.version}, {date(zero.updatedAt)}{zero.updatedBy ? ` by ${zero.updatedBy}` : ""}
                        </p>
                    )}
                </div>
                <div className="flex items-center gap-1">
                    {canManage && !readOnly && !editing && (
                        <button type="button" className={textButton} onClick={() => setEditing(true)}>
                            <Pencil size={14} className="mr-1 inline" />{written ? "Edit" : "Write"}
                        </button>
                    )}
                    {written && !editing && (
                        <button type="button" className={textButton} aria-expanded={expanded} onClick={() => setOpen(!expanded)}>
                            {expanded ? <ChevronUp size={16} /> : <ChevronDown size={16} />}
                            <span className="sr-only">{expanded ? "Hide" : "Show"}</span>
                        </button>
                    )}
                </div>
            </div>

            {error && <p className="mt-2 text-sm text-red-600 dark:text-red-400">{error}</p>}

            {!canManage && written && (
                mine === "accepted"
                    ? <p className="mt-2 flex items-center gap-1 text-sm text-emerald-700 dark:text-emerald-400">
                        <CheckCircle2 size={16} /> You accepted it{zero.myAcceptedAt ? ` on ${date(zero.myAcceptedAt)}` : ""}.
                    </p>
                    : <p role="status" className="mt-2 rounded-md bg-amber-50 p-2 text-sm text-amber-900 dark:bg-amber-950 dark:text-amber-200">
                        {mine === "outdated" ? "It changed since you accepted it. Please read it again." : "Please read what the table agrees on before you play."}
                    </p>
            )}

            {editing ? (
                <EditForm zero={zero} busy={busy} onCancel={() => setEditing(false)}
                    onSave={async request => {
                        if (await run(() => writeSessionZero(campaignId, request), "Could not save session zero.")) {
                            setEditing(false);
                        }
                    }} />
            ) : expanded && (
                <div className="mt-3 space-y-3 text-sm">
                    {!written && (
                        <p className="text-zinc-500">
                            {canManage
                                ? "Write down the tone, house rules and expectations, and the table accepts them before you play."
                                : "Your GM hasn't written session zero yet."}
                        </p>
                    )}
                    {written && SECTIONS.map(section => zero[section.key] && (
                        <div key={section.key}>
                            <h3 className="text-xs font-semibold uppercase tracking-wide text-zinc-500">{section.label}</h3>
                            <p className="mt-1 whitespace-pre-wrap text-zinc-800 dark:text-zinc-200">{zero[section.key]}</p>
                        </div>
                    ))}
                    {written && <p className="text-xs text-zinc-500">The lines and veils below are part of it.</p>}
                    {mustAnswer && !readOnly && (
                        <button type="button" className={primaryButton} disabled={busy}
                            onClick={() => run(() => acceptSessionZero(campaignId, zero.version), "Could not accept it.")}>
                            I've read it and accept
                        </button>
                    )}
                    {canManage && written && zero.members && <Answers zero={zero} />}
                </div>
            )}
        </Panel>
    );
}

function Panel({ children }: { children: React.ReactNode }) {
    return <div className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950">{children}</div>;
}

function Answers({ zero }: { zero: SessionZero }) {
    const members = zero.members ?? [];
    const { accepted, total } = acceptedCount(members, zero.version);
    const label = { accepted: "accepted", outdated: "accepted an older version", missing: "not yet" };
    const tone = {
        accepted: "text-emerald-700 dark:text-emerald-400",
        outdated: "text-amber-700 dark:text-amber-400",
        missing: "text-zinc-500"
    };
    return (
        <div className="border-t border-zinc-200 pt-3 dark:border-zinc-800">
            <h3 className="text-xs font-semibold uppercase tracking-wide text-zinc-500">Accepted by {accepted} of {total}</h3>
            <ul className="mt-1 space-y-0.5">
                {members.filter(member => member.role !== "OWNER").map(member => {
                    const state = answerState(member.acceptedVersion, zero.version);
                    return (
                        <li key={member.username} className="flex justify-between gap-2">
                            <span className="text-zinc-800 dark:text-zinc-200">{member.displayName || member.username}</span>
                            <span className={tone[state]}>{label[state]}</span>
                        </li>
                    );
                })}
            </ul>
        </div>
    );
}

function EditForm({ zero, busy, onSave, onCancel }: {
    zero: SessionZero;
    busy: boolean;
    onSave: (request: { tone: string; houseRules: string; expectations: string; version: number; askAgain: boolean }) => void;
    onCancel: () => void;
}) {
    const [text, setText] = useState({ tone: zero.tone ?? "", houseRules: zero.houseRules ?? "", expectations: zero.expectations ?? "" });
    const [askAgain, setAskAgain] = useState(true);
    return (
        <form className={`mt-3 ${formBox}`} onSubmit={event => {
            event.preventDefault();
            onSave({ ...text, version: zero.version, askAgain });
        }}>
            {SECTIONS.map(section => (
                <label key={section.key} className="block text-sm">
                    <span className="font-medium text-zinc-700 dark:text-zinc-300">{section.label}</span>
                    <textarea aria-label={section.label} className={`${inputClass} mt-1`} rows={4} maxLength={20000} placeholder={section.hint}
                        value={text[section.key]} onChange={event => setText({ ...text, [section.key]: event.target.value })} />
                </label>
            ))}
            {zero.version > 0 && (
                <label className="flex items-center gap-2 text-sm text-zinc-700 dark:text-zinc-300">
                    <input type="checkbox" checked={askAgain} onChange={() => setAskAgain(!askAgain)} />
                    Ask everyone to accept it again (untick for a typo)
                </label>
            )}
            <div className="flex gap-2">
                <button type="submit" className={primaryButton} disabled={busy}>Save</button>
                <button type="button" className={plainButton} onClick={onCancel}>Cancel</button>
            </div>
        </form>
    );
}
