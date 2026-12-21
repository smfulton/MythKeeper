import { useState } from "react";
import { ArrowRightLeft, Pencil } from "lucide-react";

import type { LootData } from "../hooks/useLoot";
import { editItem, moveItem, removeItem } from "../services/lootApi";
import type { LootItem, LootPlace } from "../types/loot";
import { likelyPlace, placesFor, wholeNumber } from "../utils/loot";
import LootItemForm from "./LootItemForm";
import { formBox, iconButton, inputClass, plainButton, primaryButton } from "./lootStyles";

interface Props {
    campaignId: string;
    data: LootData;
    isGm: boolean;
    item: LootItem;
    /** Who has it. */
    place: LootPlace;
    editable: boolean;
}

/** In the menu of places: it is used up, sold or lost. */
const GONE = "gone";

/** One item, with moving, removing and editing for those who may. */
export default function LootItemRow({ campaignId, data, isGm, item, place, editable }: Props) {
    const [open, setOpen] = useState<"move" | "edit" | null>(null);
    const close = () => setOpen(null);

    return (
        <li className="space-y-2 py-1.5">
            <div className="flex items-start gap-1">
                <div className="min-w-0 flex-1">
                    <p className="break-words text-zinc-900 dark:text-zinc-100">
                        {item.name}
                        {item.quantity > 1 && <span className="text-zinc-500"> × {item.quantity.toLocaleString("en-US")}</span>}
                    </p>
                    {item.notes && <p className="whitespace-pre-line break-words text-xs text-zinc-500">{item.notes}</p>}
                    {item.gmNotes && (
                        <p className="whitespace-pre-line break-words text-xs text-amber-700 dark:text-amber-400">GMs only: {item.gmNotes}</p>
                    )}
                </div>
                {editable && (
                    <>
                        <button type="button" onClick={() => setOpen(open === "move" ? null : "move")} aria-expanded={open === "move"} aria-label={`Move or remove ${item.name}`} title="Move or remove" className={iconButton}>
                            <ArrowRightLeft size={16} />
                        </button>
                        <button type="button" onClick={() => setOpen(open === "edit" ? null : "edit")} aria-expanded={open === "edit"} aria-label={`Edit ${item.name}`} title="Edit" className={iconButton}>
                            <Pencil size={16} />
                        </button>
                    </>
                )}
            </div>
            {editable && open === "move" && <MoveForm campaignId={campaignId} data={data} isGm={isGm} item={item} place={place} onClose={close} />}
            {editable && open === "edit" && (
                <LootItemForm
                    item={item}
                    isGm={isGm}
                    busy={data.busy}
                    onSubmit={texts => data.act(() => editItem(campaignId, item.id, texts), "Could not change it.")}
                    onClose={close}
                />
            )}
        </li>
    );
}

function MoveForm({ campaignId, data, isGm, item, place, onClose }: Omit<Props, "editable"> & { onClose: () => void }) {
    const loot = data.loot;
    const [quantity, setQuantity] = useState(String(item.quantity));
    const [target, setTarget] = useState(() => loot ? likelyPlace(loot, place.key) : "");
    if (!loot) {
        return null;
    }
    const places = placesFor(loot, isGm).filter(other => other.key !== place.key);
    const count = wholeNumber(quantity);
    const to = places.find(other => other.key === target);

    async function submit(event: React.FormEvent) {
        event.preventDefault();
        if (count === null || (!to && target !== GONE)) {
            return;
        }
        const done = await data.act(() => to
            ? moveItem(campaignId, item.id, place.holder, to.holder, count)
            : removeItem(campaignId, item.id, place.holder, count), "Could not move it.");
        if (done) {
            onClose();
        }
    }

    return (
        <form onSubmit={submit} className={formBox}>
            <div className="flex flex-wrap items-end gap-2">
                <label>
                    <span className="block text-xs text-zinc-500">How many</span>
                    <input type="number" value={quantity} onChange={e => setQuantity(e.target.value)} min={1} max={item.quantity} step={1} required className={`${inputClass} w-24`} />
                </label>
                <label className="min-w-0 flex-1">
                    <span className="block text-xs text-zinc-500">To</span>
                    <select value={to || target === GONE ? target : ""} onChange={e => setTarget(e.target.value)} required className={`${inputClass} w-full`}>
                        <option value="" disabled>Choose…</option>
                        {places.map(other => <option key={other.key} value={other.key}>{other.label}</option>)}
                        <option value={GONE}>Used up, sold or lost</option>
                    </select>
                </label>
            </div>
            <div className="flex justify-end gap-2">
                <button type="button" onClick={onClose} className={plainButton}>Cancel</button>
                <button type="submit" disabled={data.busy || count === null || (!to && target !== GONE)} className={primaryButton}>
                    {target === GONE ? "Remove" : "Move"}
                </button>
            </div>
        </form>
    );
}
