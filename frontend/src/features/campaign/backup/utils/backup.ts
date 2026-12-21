import { slugify } from "../../utils/campaignPaths";

export const BACKUP_FORMAT = "mythkeeper-campaign";

/** Files larger than this are refused before they are read. */
export const MAX_FILE_BYTES = 20 * 1024 * 1024;

/** "The Hollow King" → "the-hollow-king.mythkeeper.json", as the server names it. */
export function backupFileName(campaignName: string): string {
    return `${slugify(campaignName) || "campaign"}.mythkeeper.json`;
}

/** The parsed file, or why it isn't a campaign file. The server checks the rest. */
export function parseBackup(text: string): { backup: { campaign?: { name?: string } } } | { error: string } {
    let parsed: unknown;
    try {
        parsed = JSON.parse(text);
    } catch {
        return { error: "This file isn't a MythKeeper campaign file." };
    }
    if (typeof parsed !== "object" || parsed === null || (parsed as { format?: unknown }).format !== BACKUP_FORMAT) {
        return { error: "This file isn't a MythKeeper campaign file." };
    }
    return { backup: parsed as { campaign?: { name?: string } } };
}

/** Let the browser save it. */
export function saveFile(blob: Blob, name: string) {
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = name;
    link.click();
    window.setTimeout(() => URL.revokeObjectURL(url), 10_000);
}
