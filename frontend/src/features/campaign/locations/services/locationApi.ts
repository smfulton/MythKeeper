import { api } from "../../../../api/client";

import type { LocationRequest, LocationResponse } from "../types/location";

const base = (campaignId: number) => `/v1/campaigns/${campaignId}/locations`;

export async function getLocations(campaignId: number): Promise<LocationResponse[]> {
    const response = await api.get<LocationResponse[]>(base(campaignId));
    return response.data;
}

export async function createLocation(
    campaignId: number,
    request: LocationRequest
): Promise<LocationResponse> {
    const response = await api.post<LocationResponse>(base(campaignId), request);
    return response.data;
}

export async function updateLocation(
    campaignId: number,
    locationId: number,
    request: LocationRequest
): Promise<LocationResponse> {
    const response = await api.put<LocationResponse>(`${base(campaignId)}/${locationId}`, request);
    return response.data;
}

export async function deleteLocation(campaignId: number, locationId: number): Promise<void> {
    await api.delete(`${base(campaignId)}/${locationId}`);
}
