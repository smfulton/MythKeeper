import { useState } from "react";

import type { LootItem, LootItemTexts } from "../types/loot";
import { wholeNumber } from "../utils/loot";
import { formBox, inputClass, plainButton, primaryButton } from "./lootStyles";

interface Props {
    /** Null adds a new one. */
    item: LootItem | null;
    isGm: boolean;
    busy: boolean;
    /** The quantity counts only for a new one. Whether it worked. */
    onSubmit: (texts: LootItemTexts, quantity: number) => Promise<boolean>;
    onClose: () => void;
}

/** Adds an item, or changes its texts. How many there are changes by moving, removing and adding. */
export default function LootItemForm({ item, isGm, busy, onSubmit, onClose }: Props) {
    const [name, setName] = useState(item?.name ?? "");
    const [quantity, setQuantity] = useState("1");
    const [notes, setNotes] = useState(item?.notes ?? "");
    const [gmNotes, setGmNotes] = useState(item?.gmNotes ?? "");
    const count = item ? 1 : wholeNumber(quantity);

    async function submit(event: React.FormEvent) {
        event.preventDefault();
        if (count !== null && await onSubmit({ name: name.trim(), notes, gmNotes }, count)) {
            onClose();
        }
    }

    return (
        <form onSubmit={submit} className={formBox}>
            <div className="flex gap-2">
                <label className="min-w-0 flex-1">
                    <span className="block text-xs text-zinc-500">Item</span>
                    <input value={name} onChange={e => setName(e.target.value)} maxLength={100} required autoComplete="off" autoFocus className={`${inputClass} w-full`} />
                </label>
                {!item && (
                    <label>
                        <span className="block text-xs text-zinc-500">How many</span>
                        <input type="number" value={quantity} onChange={e => setQuantity(e.target.value)} min={1} max={1_000_000} step={1} required className={`${inputClass} w-24`} />
                    </label>
                )}
            </div>
            <label className="block">
                <span className="block text-xs text-zinc-500">Notes (optional)</span>
                <textarea value={notes} onChange={e => setNotes(e.target.value)} maxLength={1000} rows={2} className={`${inputClass} w-full`} />
            </label>
            {isGm && (
                <label className="block">
                    <span className="block text-xs text-zinc-500">GM notes (optional, players never see them)</span>
                    <textarea value={gmNotes} onChange={e => setGmNotes(e.target.value)} maxLength={1000} rows={2} className={`${inputClass} w-full`} />
                </label>
            )}
            <div className="flex justify-end gap-2">
                <button type="button" onClick={onClose} className={plainButton}>Cancel</button>
                <button type="submit" disabled={busy || !name.trim() || count === null} className={primaryButton}>{item ? "Save" : "Add"}</button>
            </div>
        </form>
    );
}
