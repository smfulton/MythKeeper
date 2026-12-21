import { api } from "../../../../api/client";

import type { Advancement, AdvancementMode, AwardKind } from "../types/advancement";

const base = (campaignId: string) => `/v1/campaigns/${campaignId}/advancement`;

/** Every change answers with all of it as it is now. */
async function answer(request: Promise<{ data: Advancement }>): Promise<Advancement> {
    return (await request).data;
}

export const getAdvancement = (campaignId: string) => answer(api.get<Advancement>(base(campaignId)));

export const setAdvancementMode = (campaignId: string, mode: AdvancementMode) =>
    answer(api.put<Advancement>(`${base(campaignId)}/mode`, { mode }));

/** {@code split} (XP only): {@code amount} is shared evenly; otherwise each gets it. */
export const giveAward = (campaignId: string, kind: AwardKind, amount: number, split: boolean, reason: string, characterIds: string[]) =>
    answer(api.post<Advancement>(`${base(campaignId)}/awards`, {
        kind, amount, split, reason: reason.trim() || null, characters: characterIds.map(characterId => ({ characterId }))
    }));

export const takeBackAward = (campaignId: string, awardId: string) =>
    answer(api.delete<Advancement>(`${base(campaignId)}/awards/${awardId}`));
