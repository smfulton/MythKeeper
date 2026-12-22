import type { DiceSkin } from "../../../dice/skin";
import type { DrawingChange } from "../../maps/drawings/drawing";
import type { MapFog, MapGrid } from "../../maps/types/map";
import type { CombatResponse, MapTokenResponse } from "../../maps/tokens/token";

export type LiveMessageKind = "CHAT" | "EMOTE" | "ROLL" | "PRIVATE_NOTE" | "PUBLIC_NOTE" | "DM_NOTE" | "SYSTEM";

/**
 * TABLE: everyone; GM: owner, DMs and the author; AUTHOR: only the author (not even the DM);
 * WHISPER: the author and one recipient.
 */
export type LiveAudience = "TABLE" | "GM" | "AUTHOR" | "WHISPER";

export type SpeakerKind = "USER" | "CHARACTER" | "NPC";

export interface Die {
    value: number;
    kept: boolean;
    /** Reserved for other game systems. */
    exploded?: boolean;
    success?: boolean;
}

export interface RollTerm {
    type: "dice" | "number";
    /** 1 or -1. */
    sign: number;
    count?: number;
    sides?: number;
    /** e.g. "kh1". */
    keep?: string;
    /** The term's value: the sum of its kept dice, or the number. */
    value?: number;
    dice?: Die[];
}

export interface DiceRoll {
    expression: string;
    total: number;
    breakdown: string;
    terms: RollTerm[];
    /** What the result means in the game, when a sheet's roll says so: "Failure". */
    outcome?: string;
}

export interface RollDetail {
    rolls: DiceRoll[];
}

export interface SpeakerOption {
    kind: SpeakerKind;
    /** Null for USER. */
    id: string | null;
    name: string;
}

export interface SpeakAs {
    kind: SpeakerKind;
    id: string | null;
}

export interface LiveSessionResponse {
    id: string;
    campaignId: string;
    gameSessionId: string;
    sessionNumber: number;
    sessionTitle: string;
    startedByName: string | null;
    startedAt: string;
    /** Null while running. */
    endedAt: string | null;
    /** The map the players see, or null. */
    activeMap: LiveMapResponse | null;
}

/** The map shown to the table; its picture is at /maps/{id}/image. */
export interface LiveMapResponse {
    id: string;
    name: string;
    width: number;
    height: number;
    grid: MapGrid | null;
    fog: MapFog;
}

export type MeasureShape = "RULER" | "CONE" | "CIRCLE" | "LINE" | "CUBE";

export interface LiveMessageResponse {
    id: string;
    liveSessionId: string;
    kind: LiveMessageKind;
    audience: LiveAudience;
    /** Null for system messages. */
    authorUsername: string | null;
    authorName: string | null;
    /** Shown instead of authorName when set: a character or NPC. */
    speakerName: string | null;
    speakerKind: SpeakerKind | null;
    /** Whispers only. */
    recipientUsername: string | null;
    recipientName: string | null;
    /** Chat or note text; for a roll, its label (may be null). Any of them may hold [[inline rolls]]. */
    text: string | null;
    rollExpression: string | null;
    /** The total when the message holds exactly one roll. */
    rollTotal: number | null;
    /** e.g. "2d20kh1 [~3~, 17] + 5"; a die wrapped in ~ was dropped. */
    rollBreakdown: string | null;
    /** Every die of every roll; null for older messages and plain chat. */
    rollDetail: RollDetail | null;
    /** How the author's dice look; null for the usual ones. */
    dice: DiceSkin | null;
    createdAt: string;
}

export interface LiveStateResponse {
    /** Null when no live session is running. */
    session: LiveSessionResponse | null;
    /** Oldest first. */
    messages: LiveMessageResponse[];
    /** GMs: the last tap of the X-card that no GM has closed yet. Always null for players. */
    xCardTap: string | null;
}

export interface LiveEvent {
    /**
     * MAP_CHANGED carries the session with its new activeMap (which may be null). Token events
     * carry mapId and the tokens as this user may see them; TOKEN_REMOVED carries removedTokenIds
     * (deleted, just hidden from players, or now in the fog). CHARACTERS_CHANGED carries nothing: load them again.
     * HANDOUTS_CHANGED and HANDOUT_SHOWN carry handoutId: load the handouts again, and open the shown one.
     * SAFETY_CHANGED carries nothing: load the lines and veils again. X_CARD (GMs only) carries tapId.
     * SCHEDULE_CHANGED carries nothing: load the planned sessions and polls again.
     * SCREEN_CHANGED carries nothing: load the table screen again. Only GMs and the screen itself get it.
     * LOOT_CHANGED carries nothing: load the loot again. It comes on the personal queue when only GMs may notice.
     */
    type: "STARTED" | "ENDED" | "MESSAGE" | "MAP_CHANGED" | "TOKEN_ADDED" | "TOKEN_MOVED" | "TOKEN_UPDATED" | "TOKEN_REMOVED" | "COMBAT_CHANGED" | "FOG_CHANGED" | "DRAWINGS_CHANGED" | "CHARACTERS_CHANGED" | "HANDOUTS_CHANGED" | "HANDOUT_SHOWN" | "SAFETY_CHANGED" | "SCHEDULE_CHANGED" | "LOOT_CHANGED" | "JOURNAL_CHANGED" | "SESSION_ZERO_CHANGED" | "SCREEN_CHANGED" | "X_CARD" | "PING" | "VIEW" | "MEASURE";
    campaignId: string;
    session?: LiveSessionResponse | null;
    message?: LiveMessageResponse | null;
    mapId?: string;
    tokens?: MapTokenResponse[];
    removedTokenIds?: string[];
    /** COMBAT_CHANGED: the round and whose turn it is. */
    combat?: CombatResponse;
    /** FOG_CHANGED: the fog of war of the map mapId. */
    fog?: MapFog;
    /** DRAWINGS_CHANGED: what changed on the map mapId; missing when players may, or may not, draw now: load them again. */
    drawings?: DrawingChange;
    handoutId?: string;
    /** X_CARD: a random id for this tap. Nothing says who tapped. */
    tapId?: string;
    /** PING and VIEW: a point on a map (fractions 0..1); VIEW also has zoom (a multiple of "fit"). */
    signal?: LiveSignal;
}

export interface LiveSignal {
    mapId: string;
    x: number;
    y: number;
    zoom?: number;
    username: string;
    name: string;
    /** MEASURE only: from x, y to toX, toY. */
    shape?: MeasureShape;
    toX?: number;
    toY?: number;
    /** Players see this map but did not get this: it is about something in the fog. */
    gmOnly?: boolean;
}

/** A measurement on screen, with a key to tell repeats apart. */
export interface LiveMeasure extends LiveSignal {
    shape: MeasureShape;
    toX: number;
    toY: number;
    key: number;
}

/** A ping on screen: a signal plus a key to tell repeats apart. */
export interface LivePing extends LiveSignal {
    key: number;
}

export interface LiveCommandHelp {
    command: string;
    example: string;
    description: string;
    gmOnly?: boolean;
}

export const LIVE_COMMANDS: LiveCommandHelp[] = [
    { command: "/roll", example: "/roll 1d20+5 1d20+5 Attack", description: "Roll for the whole table; several rolls and 3x1d20+5 work. /r works too." },
    { command: "/gmroll", example: "/gmroll 1d20 Stealth", description: "Roll where only the GM (and you) can see it. /gr works too." },
    { command: "/selfroll", example: "/selfroll 1d20", description: "Roll only you can see. /sr works too." },
    { command: "/w", example: "/w Pip meet me outside", description: "Whisper to one person (name, or \"Two Words\" in quotes). /w gm whispers to the GMs." },
    { command: "@", example: "@Pip look behind you", description: "Let someone know: @ and a username, name or character, anywhere in a message. @gm for the GMs. Only people who can read the message." },
    { command: "/me", example: "/me draws a sword", description: "Describe an action." },
    { command: "/note", example: "/note I don't trust Halia", description: "A private note only you can ever read." },
    { command: "/pubnote", example: "/pubnote We bought 50 ft of rope", description: "A note for the table, added to the session summary." },
    { command: "/dmnote", example: "/dmnote Glasstaff knows they're coming", description: "GM only: added to this session's GM notes.", gmOnly: true },
    { command: "/help", example: "/help", description: "Show this list." }
];

export const DICE_HELP =
    "Dice: 1d20+5, 2d6+1d4-1, d% (d100), 2d20kh1 (advantage), 2d20kl1 (disadvantage), 4d6kh3. " +
    "Inline rolls work in any message, notes and whispers included: I swing [[1d20+5]] for [[1d8+3]].";

/** The dice in the tray. */
export const TRAY_DICE = [2, 4, 6, 8, 10, 12, 20, 100] as const;

/** Who a tray roll goes to. */
export type RollMode = "everyone" | "gm" | "self";

export const ROLL_MODE_LABELS: Record<RollMode, string> = { everyone: "Everyone", gm: "GM only", self: "Only me" };

export const ROLL_MODE_COMMANDS: Record<RollMode, string> = {
    everyone: "/roll",
    gm: "/gmroll",
    self: "/selfroll"
};
