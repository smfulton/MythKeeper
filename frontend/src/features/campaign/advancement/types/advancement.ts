export type AdvancementMode = "XP" | "MILESTONES";

export type AwardKind = "XP" | "LEVEL";

export interface AdvancingCharacter {
    id: string;
    name: string;
    /** Null while nobody plays it. */
    playedBy: string | null;
    mine: boolean;
    level: number;
    xp: number;
    /** The XP for the next level where the sheet's rules say so (5th Edition), else null. */
    nextLevelAt: number | null;
}

export interface AwardShare {
    /** Null once the character was deleted. */
    characterId: string | null;
    name: string;
    amount: number;
}

export interface Award {
    id: string;
    kind: AwardKind;
    reason: string | null;
    by: string;
    at: string;
    shares: AwardShare[];
}

export interface Advancement {
    mode: AdvancementMode;
    /** The reader may award, take back and choose the mode. */
    gm: boolean;
    characters: AdvancingCharacter[];
    /** Newest first. */
    awards: Award[];
}
