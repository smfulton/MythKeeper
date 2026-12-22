import { api } from "../../../../api/client";
import type { DrawingChange, EraserStroke, MapDrawings, NewDrawing } from "./drawing";

const base = (campaignId: string, mapId: string) => `/v1/campaigns/${campaignId}/maps/${mapId}/drawings`;

export async function getDrawings(campaignId: string, mapId: string): Promise<MapDrawings> {
    return (await api.get<MapDrawings>(base(campaignId, mapId))).data;
}

export async function addDrawing(campaignId: string, mapId: string, drawing: NewDrawing): Promise<DrawingChange> {
    return (await api.post<DrawingChange>(base(campaignId, mapId), drawing)).data;
}

export async function eraseDrawings(campaignId: string, mapId: string, stroke: EraserStroke): Promise<DrawingChange> {
    return (await api.post<DrawingChange>(`${base(campaignId, mapId)}/erase`, stroke)).data;
}

/** All of one person's drawings, or everyone's with null (GMs). */
export async function clearDrawings(campaignId: string, mapId: string, username: string | null): Promise<DrawingChange> {
    return (await api.post<DrawingChange>(`${base(campaignId, mapId)}/clear`, { username })).data;
}

export async function replayDrawing(campaignId: string, mapId: string, step: "undo" | "redo"): Promise<DrawingChange> {
    return (await api.post<DrawingChange>(`${base(campaignId, mapId)}/${step}`)).data;
}

/** GMs: players see what was drawn for the GMs alone. */
export async function showDrawings(campaignId: string, mapId: string): Promise<DrawingChange> {
    return (await api.post<DrawingChange>(`${base(campaignId, mapId)}/show`)).data;
}

export async function letPlayersDraw(campaignId: string, allowed: boolean): Promise<void> {
    await api.put(`/v1/campaigns/${campaignId}/players-draw`, { allowed });
}
