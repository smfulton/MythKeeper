import { fitImport, importedValues, type SheetImport } from "../utils/dndBeyondPdf";
import { getSheet, updateSheet } from "./sheetApi";

/** Fills a character's sheet with all of an import that fits it: for a character just made from a PDF. */
export async function importIntoSheet(campaignId: string, characterId: string, found: SheetImport): Promise<void> {
    const sheet = await getSheet(campaignId, characterId);
    const { values, shown } = importedValues(sheet.values, fitImport(found, sheet.template.definition));
    if (Object.keys(values).length > 0) {
        await updateSheet(campaignId, characterId, {
            templateId: sheet.template.id,
            templateVersion: sheet.template.version,
            values,
            shown
        });
    }
}
