import { useState, type ReactNode } from "react";
import { Coins, Plus } from "lucide-react";

import type { LootData } from "../hooks/useLoot";
import { addItem, changeMoney, moveMoney } from "../services/lootApi";
import type { LootContents, LootPlace } from "../types/loot";
import { moneyText, placesFor, wholeNumber } from "../utils/loot";
import LootItemForm from "./LootItemForm";
import LootItemRow from "./LootItemRow";
import { formBox, inputClass, plainButton, primaryButton, textButton } from "./lootStyles";

interface Props {
    campaignId: string;
    data: LootData;
    isGm: boolean;
    place: LootPlace;
    title: ReactNode;
    /** Under the title. */
    note?: ReactNode;
    contents: LootContents;
    editable: boolean;
    /** More buttons, next to "Add item" and "Money". */
    actions?: ReactNode;
    children?: ReactNode;
}

/** The stash, a character or a treasure: its money, its items, and what this reader may do with them. */
export default function LootHolderCard({ campaignId, data, isGm, place, title, note, contents, editable, actions, children }: Props) {
    const [form, setForm] = useState<"item" | "money" | null>(null);
    const close = () => setForm(null);
    const currencies = data.loot?.currencies ?? [];
    const money = moneyText(contents.money, currencies);

    return (
        <section aria-label={place.label} className="space-y-2 rounded-lg border border-zinc-200 p-4 text-sm dark:border-zinc-800">
            <div>
                <h3 className="break-words font-semibold text-zinc-900 dark:text-zinc-100">{title}</h3>
                {note && <p className="text-xs text-zinc-500">{note}</p>}
            </div>
            {money && <p className="break-words font-medium text-amber-700 dark:text-amber-400">{money}</p>}
            {contents.items.length > 0 && (
                <ul className="divide-y divide-zinc-100 dark:divide-zinc-900">
                    {contents.items.map(item => (
                        <LootItemRow key={item.id} campaignId={campaignId} data={data} isGm={isGm} item={item} place={place} editable={editable} />
                    ))}
                </ul>
            )}
            {!money && contents.items.length === 0 && <p className="text-zinc-500">Nothing.</p>}
            {editable && (
                <div className="flex flex-wrap gap-x-4 gap-y-1">
                    <button type="button" onClick={() => setForm(form === "item" ? null : "item")} aria-expanded={form === "item"} className={textButton}>
                        <Plus size={14} /> Add item
                    </button>
                    {currencies.length > 0 && (
                        <button type="button" onClick={() => setForm(form === "money" ? null : "money")} aria-expanded={form === "money"} className={textButton}>
                            <Coins size={14} /> Money
                        </button>
                    )}
                    {actions}
                </div>
            )}
            {editable && form === "item" && (
                <LootItemForm
                    item={null}
                    isGm={isGm}
                    busy={data.busy}
                    onSubmit={(texts, quantity) => data.act(() => addItem(campaignId, place.holder, quantity, texts), "Could not add it.")}
                    onClose={close}
                />
            )}
            {editable && form === "money" && <MoneyForm campaignId={campaignId} data={data} isGm={isGm} place={place} onClose={close} />}
            {children}
        </section>
    );
}

function MoneyForm({ campaignId, data, isGm, place, onClose }: Pick<Props, "campaignId" | "data" | "isGm" | "place"> & { onClose: () => void }) {
    const loot = data.loot;
    const [amount, setAmount] = useState("");
    const [currency, setCurrency] = useState(loot?.currencies[0]?.id ?? "");
    const [what, setWhat] = useState("add");
    if (!loot) {
        return null;
    }
    const places = placesFor(loot, isGm).filter(other => other.key !== place.key);
    const value = wholeNumber(amount);
    // Both may have been deleted by a GM while the form was open.
    const currencyId = loot.currencies.some(one => one.id === currency) ? currency : loot.currencies[0]?.id;
    const to = places.find(other => other.key === what);

    async function submit(event: React.FormEvent) {
        event.preventDefault();
        if (value === null || !currencyId || (!to && what !== "add" && what !== "spend")) {
            return;
        }
        const done = await data.act(() => to
            ? moveMoney(campaignId, place.holder, to.holder, currencyId, value)
            : changeMoney(campaignId, place.holder, currencyId, what === "add" ? value : -value), "Could not change the money.");
        if (done) {
            onClose();
        }
    }

    return (
        <form onSubmit={submit} className={formBox}>
            <div className="flex flex-wrap gap-2">
                <select value={to || what === "spend" ? what : "add"} onChange={e => setWhat(e.target.value)} aria-label="What to do" className={`${inputClass} min-w-0 flex-1`}>
                    <option value="add">Add</option>
                    <option value="spend">Spend or lose</option>
                    {places.map(other => <option key={other.key} value={other.key}>Move to {other.label}</option>)}
                </select>
                <input type="number" value={amount} onChange={e => setAmount(e.target.value)} min={1} max={1_000_000_000} step={1} required autoFocus aria-label="Amount" placeholder="Amount" className={`${inputClass} w-28`} />
                <select value={currencyId} onChange={e => setCurrency(e.target.value)} aria-label="Currency" className={`${inputClass} max-w-40`}>
                    {loot.currencies.map(one => <option key={one.id} value={one.id}>{one.name}</option>)}
                </select>
            </div>
            <div className="flex justify-end gap-2">
                <button type="button" onClick={onClose} className={plainButton}>Cancel</button>
                <button type="submit" disabled={data.busy || value === null} className={primaryButton}>
                    {to ? "Move" : what === "spend" ? "Spend" : "Add"}
                </button>
            </div>
        </form>
    );
}
