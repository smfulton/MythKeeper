/** How a diagonal step counts when measuring. */
export type GridDiagonals = "EQUAL" | "ALTERNATE" | "EXACT";

/** A square grid, in pixels of the map's picture; one square stands for distance + unit (5 ft). */
export interface MapGrid {
    cell: number;
    offsetX: number;
    offsetY: number;
    visible: boolean;
    snap: boolean;
    distance: number;
    unit: string;
    diagonals: GridDiagonals;
}

export interface CampaignMapResponse {
    id: string;
    campaignId: string;
    name: string;
    contentType: string;
    sizeBytes: number;
    width: number;
    height: number;
    locationId: string | null;
    locationName: string | null;
    createdByName: string | null;
    grid: MapGrid | null;
    createdAt: string;
    updatedAt: string;
}

export interface UpdateMapRequest {
    name: string;
    locationId: string | null;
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
