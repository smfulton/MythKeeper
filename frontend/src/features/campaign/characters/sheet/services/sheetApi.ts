import { api } from "../../../../../api/client";
import type {
    SheetPlayAction,
    SheetRecovery,
    SheetResponse,
    SheetRollRequest,
    SheetRollResponse,
    SheetTemplateOption,
    UpdateSheetRequest
} from "../types/sheet";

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

/** The templates a character of this campaign can have, the default one first. */
export async function getSheetTemplates(campaignId: string): Promise<SheetTemplateOption[]> {
    const response = await api.get<SheetTemplateOption[]>(`/v1/campaigns/${campaignId}/sheet-templates`);
    return response.data;
}

/** The template on the page: the server refuses the request when the character has another by now. */
function shownTemplate({ template }: SheetResponse) {
    return { templateId: template.id, templateVersion: template.version };
}

/** The character's player or a GM, with or without a live session. */
export async function playSheet(sheet: SheetResponse, action: SheetPlayAction): Promise<SheetResponse> {
    const response = await api.post<SheetResponse>(
        `${url(sheet.campaignId, sheet.characterId)}/play`,
        { ...shownTemplate(sheet), ...action }
    );
    return response.data;
}

/** What the rest would give back now. */
export async function previewRest(campaignId: string, characterId: string, rest: string): Promise<SheetRecovery[]> {
    const response = await api.get<{ changes: SheetRecovery[] }>(`${url(campaignId, characterId)}/rests/${rest}`);
    return response.data.changes;
}

/** Gives back what the preview showed, without the ones at the places in skip. */
export async function takeRest(
    sheet: SheetResponse,
    rest: string,
    shown: SheetRecovery[],
    skip: number[]
): Promise<SheetResponse> {
    const response = await api.post<SheetResponse>(
        `${url(sheet.campaignId, sheet.characterId)}/rests/${rest}`,
        { ...shownTemplate(sheet), shown, skip }
    );
    return response.data;
}

/** The character's player or a GM. Rolls into the chat of the live session; most rolls need one. */
export async function rollFromSheet(
    campaignId: string,
    characterId: string,
    request: SheetRollRequest
): Promise<SheetRollResponse> {
    const response = await api.post<SheetRollResponse>(`${url(campaignId, characterId)}/rolls`, request);
    return response.data;
}

/** The character's player or a GM. What was filled in on the old template comes back with it. */
export async function changeSheetTemplate(
    campaignId: string,
    characterId: string,
    templateId: string
): Promise<SheetResponse> {
    const response = await api.put<SheetResponse>(`${url(campaignId, characterId)}/template`, { templateId });
    return response.data;
}
