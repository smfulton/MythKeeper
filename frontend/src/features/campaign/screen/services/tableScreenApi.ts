import { api } from "../../../../api/client";

/** The table screen as the GMs set it up. */
export interface TableScreen {
    /** Goes into the link; null while the screen is off. */
    code: string | null;
    initiative: boolean;
    dice: boolean;
    followTurn: boolean;
    curtain: boolean;
    /** The handout it shows over the map. */
    handoutId: string | null;
    /** The QR code to join covers it. */
    invite: boolean;
    /** How many screens are connected now. */
    watching: number;
}

export type TableScreenSettings = Pick<TableScreen, "initiative" | "dice" | "followTurn" | "curtain">;

const base = (campaignId: string) => `/v1/campaigns/${campaignId}/screen`;

export async function getTableScreen(campaignId: string): Promise<TableScreen> {
    return (await api.get<TableScreen>(base(campaignId))).data;
}

/** Switches it on, or replaces its link: the old one stops working. */
export async function newScreenLink(campaignId: string): Promise<TableScreen> {
    return (await api.post<TableScreen>(base(campaignId))).data;
}

export async function switchScreenOff(campaignId: string): Promise<void> {
    await api.delete(base(campaignId));
}

export async function changeTableScreen(campaignId: string, change: Partial<TableScreenSettings>): Promise<TableScreen> {
    return (await api.put<TableScreen>(`${base(campaignId)}/settings`, change)).data;
}

/** Null puts the handout away. */
export async function showOnScreen(campaignId: string, handoutId: string | null): Promise<TableScreen> {
    return (await api.put<TableScreen>(`${base(campaignId)}/handout`, { handoutId })).data;
}

/** The server picks or makes an invite for a player that lasts at most a day. */
export async function showInviteOnScreen(campaignId: string, shown: boolean): Promise<TableScreen> {
    return (await api.put<TableScreen>(`${base(campaignId)}/invite`, { shown })).data;
}

/** After the #, which browsers don't send to servers. */
export const screenLink = (code: string) => `${window.location.origin}/screen#${code}`;
