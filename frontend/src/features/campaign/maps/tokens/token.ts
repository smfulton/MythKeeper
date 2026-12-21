import type { CreatureSize } from "../../types/creatureSize";

export type TokenKind = "PC" | "NPC" | "ENEMY";

export type TokenHealth = "BLOODIED" | "DOWN";

/** A token as this user may see it: players get no hidden tokens and HP only on their own. */
export interface MapTokenResponse {
    id: string;
    mapId: string;
    kind: TokenKind;
    number: number;
    /** "P1", "N2", "E3". */
    code: string;
    name: string;
    characterId: string | null;
    npcId: string | null;
    ownerUsername: string | null;
    /** The picture's id; null when there is none. See pictures/pictureApi. */
    imageId: string | null;
    /** Fractions (0..1) of the map's width and height. */
    x: number;
    y: number;
    creatureSize: CreatureSize;
    /** 5 ft squares along each side: 0.5 (Tiny) to 6. The map's grid may have other squares: see gridSquares. */
    size: number;
    /** GM only: the character's or NPC's own size, or the one an enemy was added with. */
    normalSize: CreatureSize | null;
    rotation: number;
    hidden: boolean;
    locked: boolean;
    hp: number | null;
    maxHp: number | null;
    health: TokenHealth | null;
    /** May end in the rounds left: "Poisoned (3)". */
    conditions: string[];
    /** Place in the turn order; null when not in it. */
    initiative: number | null;
    /** GM only: the enemy group it is in; null when none. */
    groupId: string | null;
    groupName: string | null;
    /** Everyone: the group's colour on the map, or null. */
    groupColor: GroupColor | null;
    /** GM only: the name players see, when it isn't this one. */
    playerName: string | null;
    version: number;
}

/** Whose turn it is on a map. */
export interface CombatResponse {
    mapId: string;
    /** 0 when no combat is running. */
    round: number;
    /** Null also when a token hidden from this player is acting. */
    turnTokenId: string | null;
}

export interface AddTokensRequest {
    kind: TokenKind;
    characterId?: string;
    npcId?: string;
    name?: string;
    count?: number;
    x: number;
    y: number;
    hp?: number;
    maxHp?: number;
    hidden?: boolean;
    /** Enemies; characters and NPCs bring their own. */
    creatureSize?: CreatureSize;
    /** Enemies: max HP rolled for each, like "2d8+2". */
    hpDice?: string;
    /** Enemies: the name players see, numbered like the name. */
    playerName?: string;
}

/** When the names under the tokens show; each person picks. */
export type PlateMode = "always" | "hover" | "never";

export interface UpdateTokenGroupRequest {
    name?: string;
    /** For every token in the group. */
    hidden?: boolean;
    locked?: boolean;
    /** "" for none. */
    color?: GroupColor | "";
    /** "Shadow" makes Darkling 3 "Shadow 3" for players; "" shows them the GM's names. */
    playerName?: string;
}

/** Colours a group can be marked with, as the server names them. */
export const GROUP_COLORS = {
    amber: "#f59e0b", cyan: "#06b6d4", lime: "#84cc16", violet: "#8b5cf6",
    pink: "#ec4899", orange: "#f97316", teal: "#14b8a6", blue: "#3b82f6"
} as const;

export type GroupColor = keyof typeof GROUP_COLORS;

/** The GM's change to many tokens at once. */
export interface BulkTokenRequest {
    tokenIds: string[];
    damage?: number;
    heal?: number;
    /** Those who saved: half the damage. */
    halfIds?: string[];
    addConditions?: string[];
    removeConditions?: string[];
}

export interface TokenMove {
    id: string;
    x: number;
    y: number;
    version?: number;
}

export interface UpdateTokenRequest {
    name?: string;
    hidden?: boolean;
    locked?: boolean;
    creatureSize?: CreatureSize;
    /** Squares; left out, the usual number for the size. */
    size?: number;
    rotation?: number;
    hp?: number;
    maxHp?: number;
    clearHp?: boolean;
    conditions?: string[];
    initiative?: number;
    clearInitiative?: boolean;
    /** Enemies: the name players see; "" shows them the GM's. */
    playerName?: string;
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
    characterId?: string;
    npcId?: string;
    /** An existing token being moved from the panel. */
    tokenId?: string;
}
