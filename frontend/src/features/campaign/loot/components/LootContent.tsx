import { useState } from "react";
import { Gift, Pencil, Split, Trash2 } from "lucide-react";

import type { LootData } from "../hooks/useLoot";
import { addTreasure, deleteTreasure, giveOutTreasure, renameTreasure } from "../services/lootApi";
import type { Loot, LootTreasure } from "../types/loot";
import { characterKey, STASH, treasureKey } from "../utils/loot";
import CurrencySettings from "./CurrencySettings";
import LootHolderCard from "./LootHolderCard";
import { inputClass, primaryButton, textButton } from "./lootStyles";
import SplitForm from "./SplitForm";

interface Props {
    campaignId: string;
    isGm: boolean;
    data: LootData;
}

/** The stash, who carries what, and for GMs what they prepared. Used on the campaign page and at the live table. */
export default function LootContent({ campaignId, isGm, data }: Props) {
    const { loot, error } = data;
    const [splitting, setSplitting] = useState(false);
    const shared = { campaignId, data, isGm };

    return (
        <div className="space-y-4">
            {error && <p className="text-sm text-red-500" role="alert">{error}</p>}
            {!loot && !error && <p className="text-sm text-zinc-500">Loading the loot...</p>}
            {loot && (
                <>
                    {isGm && loot.currencies.length === 0 && (
                        <div className="space-y-2 rounded-lg border border-dashed border-zinc-300 p-4 text-sm dark:border-zinc-700">
                            <p className="text-zinc-600 dark:text-zinc-400">To count money here, first name the kinds your game has.</p>
                            <CurrencySettings campaignId={campaignId} data={data} loot={loot} />
                        </div>
                    )}

                    <LootHolderCard
                        {...shared}
                        place={STASH}
                        title="Stash"
                        note="Shared by the party: anyone can add to it and take from it"
                        contents={loot.stash}
                        editable
                        actions={loot.stash.money.length > 0 && (
                            <button type="button" onClick={() => setSplitting(!splitting)} aria-expanded={splitting} className={textButton}>
                                <Split size={14} /> Split money
                            </button>
                        )}
                    >
                        {splitting && <SplitForm campaignId={campaignId} data={data} loot={loot} isGm={isGm} onClose={() => setSplitting(false)} />}
                    </LootHolderCard>

                    {loot.characters.length > 0 && (
                        <div className="grid grid-cols-1 items-start gap-4 sm:grid-cols-2">
                            {[...loot.characters].sort((a, b) => Number(b.mine) - Number(a.mine)).map(character => (
                                <LootHolderCard
                                    key={character.id}
                                    {...shared}
                                    place={{ key: characterKey(character.id), label: character.name, holder: { characterId: character.id } }}
                                    title={character.name}
                                    note={character.mine ? "Your character" : character.playedBy ? `Played by ${character.playedBy}` : "Nobody plays them now"}
                                    contents={character}
                                    editable={character.editable}
                                />
                            ))}
                        </div>
                    )}

                    {isGm && <Treasures {...shared} loot={loot} />}

                    {isGm && loot.currencies.length > 0 && (
                        <details className="text-sm">
                            <summary className="cursor-pointer text-zinc-600 dark:text-zinc-400">Currencies</summary>
                            <div className="mt-2">
                                <CurrencySettings campaignId={campaignId} data={data} loot={loot} />
                            </div>
                        </details>
                    )}

                    {loot.log.length > 0 && (
                        <details className="text-sm">
                            <summary className="cursor-pointer text-zinc-600 dark:text-zinc-400">What happened</summary>
                            <ul className="mt-2 max-h-64 space-y-1 overflow-y-auto">
                                {loot.log.map((line, index) => (
                                    <li key={index} className="break-words text-zinc-700 dark:text-zinc-300">
                                        <time dateTime={line.at} className="text-xs text-zinc-500">
                                            {new Date(line.at).toLocaleString(undefined, { dateStyle: "short", timeStyle: "short" })}
                                        </time>{" "}
                                        {line.text}
                                    </li>
                                ))}
                            </ul>
                        </details>
                    )}
                </>
            )}
        </div>
    );
}

/** GMs: loot that is ready to be found. */
function Treasures({ campaignId, data, isGm, loot }: Props & { loot: Loot }) {
    const [name, setName] = useState("");

    async function add(event: React.FormEvent) {
        event.preventDefault();
        if (await data.act(() => addTreasure(campaignId, name.trim()), "Could not add it.")) {
            setName("");
        }
    }

    function rename(treasure: LootTreasure) {
        const renamed = window.prompt("New name", treasure.name)?.trim();
        if (renamed && renamed !== treasure.name) {
            void data.act(() => renameTreasure(campaignId, treasure.id, renamed), "Could not rename it.");
        }
    }

    function remove(treasure: LootTreasure) {
        if (window.confirm(`Delete "${treasure.name}" and everything in it?`)) {
            void data.act(() => deleteTreasure(campaignId, treasure.id), "Could not delete it.");
        }
    }

    return (
        <section aria-label="Prepared treasure" className="space-y-3">
            <div>
                <h3 className="font-semibold text-zinc-900 dark:text-zinc-100">Prepared treasure</h3>
                <p className="text-sm text-zinc-500">Only GMs see this. Give it to the party when they find it; its name stays secret.</p>
            </div>
            {loot.treasures.map(treasure => {
                const empty = treasure.items.length === 0 && treasure.money.length === 0;
                return (
                    <LootHolderCard
                        key={treasure.id}
                        campaignId={campaignId}
                        data={data}
                        isGm={isGm}
                        place={{ key: treasureKey(treasure.id), label: treasure.name, holder: { treasureId: treasure.id } }}
                        title={treasure.name}
                        contents={treasure}
                        editable
                        actions={
                            <>
                                <button
                                    type="button"
                                    disabled={data.busy || empty}
                                    onClick={() => void data.act(() => giveOutTreasure(campaignId, treasure.id), "Could not give it out.")}
                                    title="Everything in it goes to the stash"
                                    className={textButton}
                                >
                                    <Gift size={14} /> Give to the party
                                </button>
                                <button type="button" disabled={data.busy} onClick={() => rename(treasure)} className={textButton}>
                                    <Pencil size={14} /> Rename
                                </button>
                                <button type="button" disabled={data.busy} onClick={() => remove(treasure)} className={textButton}>
                                    <Trash2 size={14} /> Delete
                                </button>
                            </>
                        }
                    />
                );
            })}
            <form onSubmit={add} className="flex flex-wrap gap-2 text-sm">
                <input value={name} onChange={e => setName(e.target.value)} maxLength={100} aria-label="Name of a new treasure" placeholder="The dragon's hoard" autoComplete="off" className={`${inputClass} min-w-0 flex-1`} />
                <button type="submit" disabled={data.busy || !name.trim()} className={primaryButton}>Prepare treasure</button>
            </form>
        </section>
    );
}
