import { useEffect, useState } from "react";
import { Award as AwardIcon, Undo2 } from "lucide-react";

import { getErrorMessage } from "../../../../api/client";
import { formBox, iconButton, inputClass, plainButton, primaryButton, textButton } from "../../loot/components/lootStyles";
import { wholeNumber } from "../../loot/utils/loot";
import { getAdvancement, giveAward, setAdvancementMode, takeBackAward } from "../services/advancementApi";
import type { Advancement, AdvancementMode, AwardKind } from "../types/advancement";
import { awardPreview, awardText, xpText } from "../utils/advancement";

interface Props {
    campaignId: string;
    /** Changes when the characters or the members changed. */
    version: string;
}

/** Levels, XP and the awards on the campaign page. Everyone sees it; GMs award. */
export default function CampaignAdvancement({ campaignId, version }: Props) {
    const [data, setData] = useState<Advancement | null>(null);
    const [error, setError] = useState("");
    const [busy, setBusy] = useState(false);
    const [reloadKey, setReloadKey] = useState(0);
    const [awarding, setAwarding] = useState(false);

    useEffect(() => {
        let cancelled = false;
        getAdvancement(campaignId)
            .then(answer => {
                if (!cancelled) {
                    setData(answer);
                }
            })
            .catch(err => {
                if (!cancelled) {
                    setError(getErrorMessage(err, "Could not load the advancement."));
                }
            });
        return () => {
            cancelled = true;
        };
    }, [campaignId, version, reloadKey]);

    async function act(change: () => Promise<Advancement>, failed: string) {
        setBusy(true);
        setError("");
        try {
            setData(await change());
            return true;
        } catch (err) {
            setError(getErrorMessage(err, failed));
            setReloadKey(key => key + 1);
            return false;
        } finally {
            setBusy(false);
        }
    }

    const xp = data?.mode === "XP";

    return (
        <div className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-950">
            <div className="flex flex-wrap items-center justify-between gap-2">
                <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">Advancement</h2>
                {data?.gm && (
                    <label className="flex items-center gap-2 text-sm text-zinc-600 dark:text-zinc-400">
                        Characters advance by
                        <select
                            className={inputClass}
                            value={data.mode}
                            disabled={busy}
                            onChange={event => act(() => setAdvancementMode(campaignId, event.target.value as AdvancementMode),
                                "Could not change it.")}
                        >
                            <option value="MILESTONES">milestones</option>
                            <option value="XP">experience points</option>
                        </select>
                    </label>
                )}
            </div>
            <p className="mb-4 text-sm text-zinc-500">
                {xp ? "Experience points and levels the GMs award, and when." : "Levels the GMs award at milestones, and when."}
            </p>

            {error && <p className="mb-3 text-sm text-red-600 dark:text-red-400">{error}</p>}
            {!data ? (!error && <p className="text-sm text-zinc-500">Loading…</p>) : (
                <div className="space-y-4 text-sm">
                    {data.characters.length === 0 ? (
                        <p className="text-zinc-500">No characters yet.</p>
                    ) : (
                        <ul className="divide-y divide-zinc-100 dark:divide-zinc-800">
                            {data.characters.map(character => (
                                <li key={character.id} className="flex flex-wrap items-baseline justify-between gap-2 py-1.5">
                                    <span>
                                        <span className="font-medium text-zinc-900 dark:text-zinc-100">{character.name}</span>
                                        <span className="text-zinc-500"> · {character.playedBy ?? "nobody plays them"}</span>
                                    </span>
                                    <span className="text-zinc-700 dark:text-zinc-300">
                                        Level {character.level}
                                        {xp && <span className="text-zinc-500"> · {xpText(character)}</span>}
                                    </span>
                                </li>
                            ))}
                        </ul>
                    )}

                    {data.gm && data.characters.length > 0 && (awarding ? (
                        <AwardForm data={data} busy={busy} onClose={() => setAwarding(false)}
                            onSubmit={(kind, amount, split, reason, ids) =>
                                act(() => giveAward(campaignId, kind, amount, split, reason, ids), "Could not award it.")} />
                    ) : (
                        <button type="button" className={textButton} onClick={() => setAwarding(true)}>
                            <AwardIcon size={16} /> Award {xp ? "XP or a level" : "a level"}
                        </button>
                    ))}

                    <div>
                        <h3 className="mb-1 font-medium text-zinc-900 dark:text-zinc-100">History</h3>
                        {data.awards.length === 0 ? (
                            <p className="text-zinc-500">Nothing awarded yet.</p>
                        ) : (
                            <ul className="space-y-1.5">
                                {data.awards.map(award => (
                                    <li key={award.id} className="flex items-start justify-between gap-2">
                                        <span>
                                            <span className="text-zinc-900 dark:text-zinc-100">{awardText(award)}</span>
                                            {award.reason && <span className="text-zinc-600 dark:text-zinc-400"> — {award.reason}</span>}
                                            <span className="block text-xs text-zinc-500">
                                                {award.by}, {new Date(award.at).toLocaleString(undefined, { dateStyle: "short", timeStyle: "short" })}
                                            </span>
                                        </span>
                                        {data.gm && (
                                            <button
                                                type="button"
                                                className={iconButton}
                                                disabled={busy}
                                                title="Take back"
                                                aria-label={`Take back ${awardText(award)}`}
                                                onClick={() => {
                                                    if (window.confirm(`Take back "${awardText(award)}" from the characters still here?`)) {
                                                        act(() => takeBackAward(campaignId, award.id), "Could not take it back.");
                                                    }
                                                }}
                                            >
                                                <Undo2 size={16} />
                                            </button>
                                        )}
                                    </li>
                                ))}
                            </ul>
                        )}
                    </div>
                </div>
            )}
        </div>
    );
}

interface FormProps {
    data: Advancement;
    busy: boolean;
    onClose: () => void;
    onSubmit: (kind: AwardKind, amount: number, split: boolean, reason: string, characterIds: string[]) => Promise<boolean>;
}

/** Starts with the characters someone plays, or all of them while nobody plays any. */
function AwardForm({ data, busy, onClose, onSubmit }: FormProps) {
    const xpMode = data.mode === "XP";
    const [kind, setKind] = useState<AwardKind>(xpMode ? "XP" : "LEVEL");
    const [amount, setAmount] = useState(xpMode ? "" : "1");
    const [split, setSplit] = useState(false);
    const [reason, setReason] = useState("");
    const [chosen, setChosen] = useState<string[]>(() => {
        const played = data.characters.filter(character => character.playedBy !== null);
        return (played.length > 0 ? played : data.characters).map(character => character.id);
    });

    const who = data.characters.filter(character => chosen.includes(character.id));
    const value = wholeNumber(amount);
    const preview = value === null ? null : awardPreview(kind, value, kind === "XP" && split, who.map(character => character.name));

    async function submit(event: React.FormEvent) {
        event.preventDefault();
        if (value !== null && preview && await onSubmit(kind, value, kind === "XP" && split, reason, who.map(character => character.id))) {
            onClose();
        }
    }

    return (
        <form className={formBox} onSubmit={submit}>
            <div className="flex flex-wrap items-center gap-2">
                {xpMode && (
                    <select className={inputClass} value={kind} aria-label="What to award"
                        onChange={event => {
                            setKind(event.target.value as AwardKind);
                            setAmount(event.target.value === "LEVEL" ? "1" : "");
                        }}>
                        <option value="XP">XP</option>
                        <option value="LEVEL">Levels</option>
                    </select>
                )}
                <input className={`${inputClass} w-28`} inputMode="numeric" placeholder={kind === "XP" ? "XP" : "Levels"}
                    aria-label="How much" value={amount} onChange={event => setAmount(event.target.value)} />
                {kind === "XP" && (
                    <select className={inputClass} value={split ? "split" : "each"} aria-label="Each or split"
                        onChange={event => setSplit(event.target.value === "split")}>
                        <option value="each">to each</option>
                        <option value="split">split between them</option>
                    </select>
                )}
            </div>
            <input className={`${inputClass} w-full`} placeholder="Why (optional), like “Defeated the ogre”" maxLength={500}
                aria-label="Reason" value={reason} onChange={event => setReason(event.target.value)} />
            <fieldset className="flex flex-wrap gap-x-4 gap-y-1">
                <legend className="sr-only">Who gets it</legend>
                {data.characters.map(character => (
                    <label key={character.id} className="flex items-center gap-1.5 text-zinc-700 dark:text-zinc-300">
                        <input type="checkbox" checked={chosen.includes(character.id)}
                            onChange={event => setChosen(current => event.target.checked
                                ? [...current, character.id]
                                : current.filter(id => id !== character.id))} />
                        {character.name}
                    </label>
                ))}
            </fieldset>
            <p className="text-zinc-600 dark:text-zinc-400">{preview ?? "Choose how much and who gets it."}</p>
            <div className="flex gap-2">
                <button type="submit" className={primaryButton} disabled={busy || !preview}>Award</button>
                <button type="button" className={plainButton} onClick={onClose}>Cancel</button>
            </div>
        </form>
    );
}
