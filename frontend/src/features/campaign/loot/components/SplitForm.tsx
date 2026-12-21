import { useState } from "react";

import type { LootData } from "../hooks/useLoot";
import { splitMoney } from "../services/lootApi";
import type { Loot } from "../types/loot";
import { moneyText, share, wholeNumber } from "../utils/loot";
import { formBox, inputClass, plainButton, primaryButton } from "./lootStyles";

interface Props {
    campaignId: string;
    data: LootData;
    loot: Loot;
    isGm: boolean;
    onClose: () => void;
}

/** Splits money from the stash evenly. Starts with all of it, between the characters someone plays. */
export default function SplitForm({ campaignId, data, loot, isGm, onClose }: Props) {
    const characters = loot.characters.filter(character => isGm || character.playedBy !== null);
    const [amounts, setAmounts] = useState<Record<string, string>>(
        () => Object.fromEntries(loot.stash.money.map(part => [part.currencyId, String(part.amount)])));
    const [chosen, setChosen] = useState<string[]>(
        () => characters.filter(character => character.playedBy !== null).map(character => character.id));

    const between = characters.filter(character => chosen.includes(character.id));
    const currencies = loot.currencies.filter(currency => loot.stash.money.some(part => part.currencyId === currency.id));
    const money = currencies.flatMap(currency => {
        const amount = wholeNumber(amounts[currency.id] ?? "");
        return amount === null ? [] : [{ currencyId: currency.id, amount }];
    });
    const parts = money.map(part => ({ currencyId: part.currencyId, ...share(part.amount, between.length) }));
    const each = moneyText(parts.map(part => ({ currencyId: part.currencyId, amount: part.each })), currencies);
    const rest = moneyText(parts.map(part => ({ currencyId: part.currencyId, amount: part.rest })), currencies);

    async function submit(event: React.FormEvent) {
        event.preventDefault();
        if (each && await data.act(() => splitMoney(campaignId, money, between.map(character => character.id)), "Could not split it.")) {
            onClose();
        }
    }

    return (
        <form onSubmit={submit} className={formBox}>
            <div className="flex flex-wrap gap-3">
                {currencies.map(currency => (
                    <label key={currency.id}>
                        <span className="block text-xs text-zinc-500">{currency.name}</span>
                        <input
                            type="number"
                            value={amounts[currency.id] ?? ""}
                            onChange={e => setAmounts(current => ({ ...current, [currency.id]: e.target.value }))}
                            min={0}
                            max={loot.stash.money.find(part => part.currencyId === currency.id)?.amount}
                            step={1}
                            className={`${inputClass} w-28`}
                        />
                    </label>
                ))}
            </div>
            <fieldset className="flex flex-wrap gap-x-4 gap-y-1">
                <legend className="text-xs text-zinc-500">Between</legend>
                {characters.map(character => (
                    <label key={character.id} className="flex items-center gap-1.5">
                        <input
                            type="checkbox"
                            checked={chosen.includes(character.id)}
                            onChange={e => setChosen(current => e.target.checked
                                ? [...current, character.id] : current.filter(id => id !== character.id))}
                        />
                        {character.name}
                    </label>
                ))}
            </fieldset>
            <p role="status" className="text-zinc-600 dark:text-zinc-400">
                {each
                    ? `Each gets ${each}.${rest ? ` ${rest} stays in the stash.` : ""}`
                    : between.length === 0 ? "Choose who gets a share." : "That is too little to give everyone a share."}
            </p>
            <div className="flex justify-end gap-2">
                <button type="button" onClick={onClose} className={plainButton}>Cancel</button>
                <button type="submit" disabled={data.busy || !each} className={primaryButton}>Split</button>
            </div>
        </form>
    );
}
