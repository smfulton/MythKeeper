import { api } from "../../../../api/client";

import type { Loot, LootHolder, LootItemTexts } from "../types/loot";

const base = (campaignId: string) => `/v1/campaigns/${campaignId}/loot`;

/** Every change answers with the whole loot as it is now. */
async function change(request: Promise<{ data: Loot }>): Promise<Loot> {
    return (await request).data;
}

export const getLoot = (campaignId: string) => change(api.get<Loot>(base(campaignId)));

export const addItem = (campaignId: string, holder: LootHolder, quantity: number, texts: LootItemTexts) =>
    change(api.post<Loot>(`${base(campaignId)}/items`, { holder, quantity, ...texts }));

export const editItem = (campaignId: string, itemId: string, texts: LootItemTexts) =>
    change(api.put<Loot>(`${base(campaignId)}/items/${itemId}`, texts));

/** {@code holder} and {@code from}: who has it on this screen. If that has changed, it is refused. */
export const removeItem = (campaignId: string, itemId: string, holder: LootHolder, quantity: number) =>
    change(api.post<Loot>(`${base(campaignId)}/items/${itemId}/change`, { holder, change: -quantity }));

export const moveItem = (campaignId: string, itemId: string, from: LootHolder, to: LootHolder, quantity: number) =>
    change(api.post<Loot>(`${base(campaignId)}/items/${itemId}/move`, { from, to, quantity }));

/** More, or with a negative amount less. */
export const changeMoney = (campaignId: string, holder: LootHolder, currencyId: string, amount: number) =>
    change(api.post<Loot>(`${base(campaignId)}/money/change`, { holder, currencyId, change: amount }));

export const moveMoney = (campaignId: string, from: LootHolder, to: LootHolder, currencyId: string, amount: number) =>
    change(api.post<Loot>(`${base(campaignId)}/money/move`, { from, to, currencyId, amount }));

export const splitMoney = (campaignId: string, money: { currencyId: string; amount: number }[], characterIds: string[]) =>
    change(api.post<Loot>(`${base(campaignId)}/split`, { money, between: characterIds.map(characterId => ({ characterId })) }));

/** GMs only, as everything below. */
export const addCurrency = (campaignId: string, name: string) =>
    change(api.post<Loot>(`${base(campaignId)}/currencies`, { name }));

export const renameCurrency = (campaignId: string, id: string, name: string) =>
    change(api.put<Loot>(`${base(campaignId)}/currencies/${id}`, { name }));

export const deleteCurrency = (campaignId: string, id: string) =>
    change(api.delete<Loot>(`${base(campaignId)}/currencies/${id}`));

export const addTreasure = (campaignId: string, name: string) =>
    change(api.post<Loot>(`${base(campaignId)}/treasures`, { name }));

export const renameTreasure = (campaignId: string, id: string, name: string) =>
    change(api.put<Loot>(`${base(campaignId)}/treasures/${id}`, { name }));

export const deleteTreasure = (campaignId: string, id: string) =>
    change(api.delete<Loot>(`${base(campaignId)}/treasures/${id}`));

export const giveOutTreasure = (campaignId: string, id: string) =>
    change(api.post<Loot>(`${base(campaignId)}/treasures/${id}/give-out`));
