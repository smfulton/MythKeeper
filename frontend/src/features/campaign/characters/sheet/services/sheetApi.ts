import { api } from "../../../../../api/client";
import type { SheetResponse, UpdateSheetRequest } from "../types/sheet";

const url = (campaignId: string, characterId: string) =>
    `/v1/campaigns/${campaignId}/characters/${characterId}/sheet`;

export async function getSheet(campaignId: string, characterId: string): Promise<SheetResponse> {
    const response = await api.get<SheetResponse>(url(campaignId, characterId));
    return response.data;
}

/** The character's player or a GM. Fields that aren't in the request stay as they are. */
export async function updateSheet(
    campaignId: string,
    characterId: string,
    request: UpdateSheetRequest
): Promise<SheetResponse> {
    const response = await api.patch<SheetResponse>(url(campaignId, characterId), request);
    return response.data;
}
