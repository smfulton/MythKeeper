export type TokenKind = "PC" | "NPC" | "ENEMY";

export type TokenHealth = "BLOODIED" | "DOWN";

/** A token as this user may see it: players get no hidden tokens and HP only on their own. */
export interface MapTokenResponse {
    id: number;
    mapId: number;
    kind: TokenKind;
    number: number;
    /** "P1", "N2", "E3". */
    code: string;
    name: string;
    characterId: number | null;
    npcId: number | null;
    ownerUsername: string | null;
    /** Fractions (0..1) of the map's width and height. */
    x: number;
    y: number;
    size: number;
    rotation: number;
    hidden: boolean;
    locked: boolean;
    hp: number | null;
    maxHp: number | null;
    health: TokenHealth | null;
    conditions: string[];
    version: number;
}

export interface AddTokensRequest {
    kind: TokenKind;
    characterId?: number;
    npcId?: number;
    name?: string;
    count?: number;
    x: number;
    y: number;
    hp?: number;
    maxHp?: number;
    hidden?: boolean;
}

export interface TokenMove {
    id: number;
    x: number;
    y: number;
    version?: number;
}

export interface UpdateTokenRequest {
    name?: string;
    hidden?: boolean;
    locked?: boolean;
    size?: number;
    rotation?: number;
    hp?: number;
    maxHp?: number;
    clearHp?: boolean;
    conditions?: string[];
}

/** Suggestions only: any name can be typed, so nothing is tied to one game system. */
export const COMMON_CONDITIONS = [
    "Blinded", "Charmed", "Concentrating", "Deafened", "Exhausted", "Frightened", "Grappled",
    "Incapacitated", "Invisible", "Paralyzed", "Poisoned", "Prone", "Restrained", "Stunned", "Unconscious"
];

/** Colours per group; the code letter means colour is never the only way to tell them apart. */
export const TOKEN_COLORS: Record<TokenKind, { fill: string; ring: string; text: string }> = {
    PC: { fill: "#0284c7", ring: "#7dd3fc", text: "#ffffff" },
    NPC: { fill: "#d97706", ring: "#fcd34d", text: "#ffffff" },
    ENEMY: { fill: "#dc2626", ring: "#fca5a5", text: "#ffffff" }
};

/** Drag-and-drop payload when a panel row is dropped on the map. */
export const TOKEN_DRAG_TYPE = "application/x-mythkeeper-token";

export interface TokenDragData {
    kind: TokenKind;
    characterId?: number;
    npcId?: number;
    /** An existing token being moved from the panel. */
    tokenId?: number;
}
