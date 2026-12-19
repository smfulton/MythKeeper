import { api } from "../../../../api/client";

import type { CampaignMapResponse, FogStroke, MapFog, MapGrid, UpdateMapRequest } from "../types/map";

const base = (campaignId: string) => `/v1/campaigns/${campaignId}/maps`;

export async function getMaps(campaignId: string): Promise<CampaignMapResponse[]> {
    const response = await api.get<CampaignMapResponse[]>(base(campaignId));
    return response.data;
}

export async function uploadMap(
    campaignId: string,
    file: File,
    name: string,
    locationId: string | null,
    onProgress?: (fraction: number) => void
): Promise<CampaignMapResponse> {
    const form = new FormData();
    form.append("file", file);
    if (name.trim()) {
        form.append("name", name.trim());
    }
    if (locationId !== null) {
        form.append("locationId", String(locationId));
    }
    const response = await api.post<CampaignMapResponse>(base(campaignId), form, {
        // The client defaults to JSON, which would make axios turn the form into JSON.
        // With multipart, the browser adds the boundary itself.
        headers: { "Content-Type": "multipart/form-data" },
        onUploadProgress: event => {
            if (onProgress && event.total) {
                onProgress(event.loaded / event.total);
            }
        }
    });
    return response.data;
}

export async function updateMap(
    campaignId: string,
    mapId: string,
    request: UpdateMapRequest
): Promise<CampaignMapResponse> {
    const response = await api.put<CampaignMapResponse>(`${base(campaignId)}/${mapId}`, request);
    return response.data;
}

/** Sets the map's grid, or takes it away with null. */
export async function setMapGrid(campaignId: string, mapId: string, grid: MapGrid | null): Promise<CampaignMapResponse> {
    const url = `${base(campaignId)}/${mapId}/grid`;
    return (grid ? await api.put<CampaignMapResponse>(url, grid) : await api.delete<CampaignMapResponse>(url)).data;
}

/** Turns the map's fog of war on or off. */
export async function setMapFog(campaignId: string, mapId: string, enabled: boolean): Promise<MapFog> {
    return (await api.put<MapFog>(`${base(campaignId)}/${mapId}/fog`, { enabled })).data;
}

export async function paintMapFog(campaignId: string, mapId: string, stroke: FogStroke): Promise<MapFog> {
    return (await api.post<MapFog>(`${base(campaignId)}/${mapId}/fog/paint`, stroke)).data;
}

/** Reveals or hides the whole map. */
export async function fillMapFog(campaignId: string, mapId: string, reveal: boolean): Promise<MapFog> {
    return (await api.post<MapFog>(`${base(campaignId)}/${mapId}/fog/fill`, { reveal })).data;
}

export async function deleteMap(campaignId: string, mapId: string): Promise<void> {
    await api.delete(`${base(campaignId)}/${mapId}`);
}

/**
 * The image as a blob. It needs the bearer token, so an <img src> can't load it directly;
 * callers make an object URL and revoke it when done.
 */
export async function getMapImage(campaignId: string, mapId: string): Promise<Blob> {
    const response = await api.get<Blob>(`${base(campaignId)}/${mapId}/image`, { responseType: "blob" });
    return response.data;
}
