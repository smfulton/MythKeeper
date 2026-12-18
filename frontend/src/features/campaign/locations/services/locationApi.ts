import { api } from "../../../../api/client";

import type { LocationRequest, LocationResponse } from "../types/location";

const base = (campaignId: string) => `/v1/campaigns/${campaignId}/locations`;

export async function getLocations(campaignId: string): Promise<LocationResponse[]> {
    const response = await api.get<LocationResponse[]>(base(campaignId));
    return response.data;
}

export async function createLocation(
    campaignId: string,
    request: LocationRequest
): Promise<LocationResponse> {
    const response = await api.post<LocationResponse>(base(campaignId), request);
    return response.data;
}

export async function updateLocation(
    campaignId: string,
    locationId: string,
    request: LocationRequest
): Promise<LocationResponse> {
    const response = await api.put<LocationResponse>(`${base(campaignId)}/${locationId}`, request);
    return response.data;
}

export async function deleteLocation(campaignId: string, locationId: string): Promise<void> {
    await api.delete(`${base(campaignId)}/${locationId}`);
}
