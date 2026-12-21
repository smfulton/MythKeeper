import { api } from "../../../../api/client";

import type { JournalEntry, JournalEntryRequest } from "../types/journal";

const base = (campaignId: string) => `/v1/campaigns/${campaignId}/journal`;

/** My entries and everyone's shared ones, newest first. */
export async function getJournal(campaignId: string): Promise<JournalEntry[]> {
    return (await api.get<JournalEntry[]>(base(campaignId))).data;
}

export async function createJournalEntry(campaignId: string, request: JournalEntryRequest): Promise<JournalEntry> {
    return (await api.post<JournalEntry>(base(campaignId), request)).data;
}

export async function updateJournalEntry(campaignId: string, entryId: string, request: JournalEntryRequest): Promise<JournalEntry> {
    return (await api.put<JournalEntry>(`${base(campaignId)}/${entryId}`, request)).data;
}

export async function deleteJournalEntry(campaignId: string, entryId: string): Promise<void> {
    await api.delete(`${base(campaignId)}/${entryId}`);
}
