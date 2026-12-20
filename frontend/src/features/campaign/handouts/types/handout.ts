/** A text, a picture or both that the GMs show to everyone or to chosen players. */
export interface HandoutResponse {
    id: string;
    campaignId: string;
    title: string;
    body: string | null;
    /** Null without a picture; a new picture has a new id. */
    imageId: string | null;
    /** Every member has it, also those who join later. */
    everyone: boolean;
    /** When you were shown it. For GMs: when it was first shown, or null while no player has it. */
    shownAt: string | null;
    /** The chosen players who have it. Null for players: they only learn that not everyone does. */
    shownTo: HandoutReader[] | null;
    /** Null for players. */
    createdAt: string | null;
}

export interface HandoutReader {
    username: string;
    displayName: string | null;
}

export interface HandoutDraft {
    title: string;
    body: string;
    /** A new picture; null keeps what there is. */
    picture: Blob | null;
    removePicture: boolean;
}

export const HANDOUT_MAX_TITLE = 100;
export const HANDOUT_MAX_BODY = 10_000;

/** Longest side of a picture as it is sent: a handwritten letter stays readable when zoomed in. */
export const HANDOUT_PICTURE_SIZE = 2560;
