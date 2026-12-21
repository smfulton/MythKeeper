import { useState } from "react";
import { Pencil, Trash2 } from "lucide-react";

import type { LootData } from "../hooks/useLoot";
import { addCurrency, deleteCurrency, renameCurrency } from "../services/lootApi";
import type { Loot } from "../types/loot";
import { namesIn } from "../utils/loot";
import { iconButton, inputClass, primaryButton } from "./lootStyles";

interface Props {
    campaignId: string;
    data: LootData;
    loot: Loot;
}

/** GMs: the kinds of money this campaign counts. None is assumed, as every game has its own. */
export default function CurrencySettings({ campaignId, data, loot }: Props) {
    const [names, setNames] = useState("");
    const wanted = namesIn(names);

    async function add(event: React.FormEvent) {
        event.preventDefault();
        // One by one, so that they keep the order they were typed in.
        const done = await data.act(async () => {
            let latest = loot;
            for (const name of wanted) {
                latest = await addCurrency(campaignId, name);
            }
            return latest;
        }, "Could not add it.");
        if (done) {
            setNames("");
        }
    }

    function rename(id: string, before: string) {
        const name = window.prompt("New name", before)?.trim();
        if (name && name !== before) {
            void data.act(() => renameCurrency(campaignId, id, name), "Could not rename it.");
        }
    }

    return (
        <div className="space-y-2 text-sm">
            {loot.currencies.length > 0 && (
                <ul className="flex flex-wrap gap-2">
                    {loot.currencies.map(currency => (
                        <li key={currency.id} className="flex items-center gap-0.5 rounded-full border border-zinc-200 py-0.5 pl-3 pr-1 dark:border-zinc-800">
                            {currency.name}
                            <button type="button" disabled={data.busy} onClick={() => rename(currency.id, currency.name)} aria-label={`Rename ${currency.name}`} title="Rename" className={iconButton}>
                                <Pencil size={13} />
                            </button>
                            <button
                                type="button"
                                disabled={data.busy}
                                onClick={() => void data.act(() => deleteCurrency(campaignId, currency.id), "Could not delete it.")}
                                aria-label={`Delete ${currency.name}`}
                                title="Delete (only when nobody has any)"
                                className={iconButton}
                            >
                                <Trash2 size={13} />
                            </button>
                        </li>
                    ))}
                </ul>
            )}
            <form onSubmit={add} className="flex flex-wrap gap-2">
                <input value={names} onChange={e => setNames(e.target.value)} maxLength={300} aria-label="Currencies to add" placeholder="Gold, Silver, … or Credits" autoComplete="off" className={`${inputClass} min-w-0 flex-1`} />
                <button type="submit" disabled={data.busy || wanted.length === 0} className={primaryButton}>Add</button>
            </form>
        </div>
    );
}
