export interface CampaignMapResponse {
    id: number;
    campaignId: number;
    name: string;
    contentType: string;
    sizeBytes: number;
    width: number;
    height: number;
    locationId: number | null;
    locationName: string | null;
    createdByName: string | null;
    createdAt: string;
    updatedAt: string;
}

export interface UpdateMapRequest {
    name: string;
    locationId: number | null;
}

/** Matches the server's limits (CampaignMapService). */
export const MAP_MAX_BYTES = 15 * 1024 * 1024;
export const MAP_MAX_DIMENSION = 8192;
export const MAP_ACCEPT = "image/png,image/jpeg,image/webp";

export function formatBytes(bytes: number): string {
    if (bytes >= 1024 * 1024) {
        return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
    }
    return `${Math.max(1, Math.round(bytes / 1024))} KB`;
}
