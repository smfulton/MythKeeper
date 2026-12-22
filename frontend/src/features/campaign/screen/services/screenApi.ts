import axios from "axios";

import { API_BASE_URL } from "../../../../api/client";
import type { LiveMapResponse } from "../../live/types/live";
import type { MapDrawing } from "../../maps/drawings/drawing";
import type { CombatResponse, MapTokenResponse } from "../../maps/tokens/token";
import type { Picture } from "../../pictures/picture";

/** What the table screen shows. It never has anything that is hidden from players. */
export interface ScreenState {
    campaignId: string;
    campaignName: string;
    initiative: boolean;
    dice: boolean;
    followTurn: boolean;
    curtain: boolean;
    /** A session is running. */
    live: boolean;
    map: LiveMapResponse | null;
    tokens: MapTokenResponse[];
    drawings: MapDrawing[];
    /** Kept here only: which drawings are gone since. */
    goneDrawings?: Record<string, number>;
    /** Null without a map, and when the campaign doesn't use initiative. */
    combat: CombatResponse | null;
    handout: { title: string; body: string | null; imageId: string | null } | null;
    /** An invite to show as a QR code. */
    inviteCode: string | null;
}

/** Pictures under this path load with the screen's code, not with a sign-in. */
export const SCREEN_PATH = "/v1/screen";

let code = "";

/** The code of the link this page was opened with. It is sent in a header, so that no log has it. */
export function setScreenCode(next: string): void {
    code = next;
}

export const screenAuthorization = (screenCode: string) => `Screen ${screenCode}`;

/** Not the app's client: that signs in, and goes to the login page when it can't. */
const screenApi = axios.create({ baseURL: API_BASE_URL });
screenApi.interceptors.request.use(config => {
    config.headers.Authorization = screenAuthorization(code);
    return config;
});

export async function getScreenState(): Promise<ScreenState> {
    return (await screenApi.get<ScreenState>(SCREEN_PATH)).data;
}

export async function loadScreenPicture(path: string): Promise<Blob> {
    return (await screenApi.get<Blob>(path, { responseType: "blob" })).data;
}

/** The link was switched off or replaced; anything else may be a lost connection. */
export const isGone = (error: unknown) => axios.isAxiosError(error) && error.response?.status === 401;

const picture = (path: string, id: string | null): Picture | null => id == null ? null : { id, path: `${SCREEN_PATH}${path}` };

export const screenMapPicture = (mapId: string | null) => picture(`/maps/${mapId}/image`, mapId);

export const screenTokenPicture = (token: MapTokenResponse) =>
    picture(`/maps/${token.mapId}/tokens/${token.id}/image/${token.imageId}`, token.imageId);

export const screenHandoutPicture = (imageId: string | null) => picture(`/handout/image/${imageId}`, imageId);
