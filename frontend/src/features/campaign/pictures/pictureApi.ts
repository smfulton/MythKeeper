import { api } from "../../../api/client";

import type { PlayerCharacterResponse } from "../characters/types/character";
import type { MapTokenResponse } from "../maps/tokens/token";
import { loadScreenPicture, SCREEN_PATH } from "../screen/services/screenApi";
import type { NpcResponse } from "../npcs/types/npc";
import type { Picture } from "./picture";

const campaign = (campaignId: string) => `/v1/campaigns/${campaignId}`;
const tokens = (campaignId: string, mapId: string) => `${campaign(campaignId)}/maps/${mapId}/tokens`;

function pictureAt(owner: string, imageId: string | null): Picture | null {
    return imageId == null ? null : { id: imageId, path: `${owner}/image/${imageId}` };
}

export const characterPicture = (character: PlayerCharacterResponse) =>
    pictureAt(`${campaign(character.campaignId)}/characters/${character.id}`, character.imageId);

export const npcPicture = (npc: NpcResponse) =>
    pictureAt(`${campaign(npc.campaignId)}/npcs/${npc.id}`, npc.imageId);

/** Always through the token, also for a character or NPC: who sees the token may load it. */
export const tokenPicture = (campaignId: string, token: MapTokenResponse) =>
    pictureAt(`${tokens(campaignId, token.mapId)}/${token.id}`, token.imageId);

/** As a blob: it needs the bearer token (on a table screen its code), so an <img src> can't load it directly. */
export async function loadPicture(path: string): Promise<Blob> {
    if (path.startsWith(`${SCREEN_PATH}/`)) {
        return loadScreenPicture(path);
    }
    return (await api.get<Blob>(path, { responseType: "blob" })).data;
}

/** Sets a picture, or takes it away with null. */
async function change<T>(url: string, image: Blob | null, tokenIds: string[] = []): Promise<T> {
    if (!image) {
        return (await api.delete<T>(url, { params: tokenIds.length ? { tokenIds: tokenIds.join(",") } : undefined })).data;
    }
    const form = new FormData();
    form.append("file", image, "picture");
    tokenIds.forEach(id => form.append("tokenIds", id));
    // The browser adds the boundary itself; see uploadMap.
    return (await api.put<T>(url, form, { headers: { "Content-Type": "multipart/form-data" } })).data;
}

export const setCharacterPicture = (campaignId: string, characterId: string, image: Blob | null) =>
    change<PlayerCharacterResponse>(`${campaign(campaignId)}/characters/${characterId}/image`, image);

export const setNpcPicture = (campaignId: string, npcId: string, image: Blob | null) =>
    change<NpcResponse>(`${campaign(campaignId)}/npcs/${npcId}/image`, image);

/** Gives enemies one picture together. */
export const setEnemyPicture = (campaignId: string, mapId: string, tokenIds: string[], image: Blob | null) =>
    change<MapTokenResponse[]>(`${tokens(campaignId, mapId)}/image`, image, tokenIds);
