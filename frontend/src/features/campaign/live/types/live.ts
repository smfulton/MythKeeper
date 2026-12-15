export type LiveMessageKind = "CHAT" | "ROLL" | "PRIVATE_NOTE" | "PUBLIC_NOTE" | "DM_NOTE" | "SYSTEM";

/** TABLE: everyone; GM: owner, DMs and the author; AUTHOR: only the author (not even the DM). */
export type LiveAudience = "TABLE" | "GM" | "AUTHOR";

export interface LiveSessionResponse {
    id: number;
    campaignId: number;
    gameSessionId: number;
    sessionNumber: number;
    sessionTitle: string;
    startedByName: string | null;
    startedAt: string;
    /** Null while running. */
    endedAt: string | null;
}

export interface LiveMessageResponse {
    id: number;
    liveSessionId: number;
    kind: LiveMessageKind;
    audience: LiveAudience;
    /** Null for system messages. */
    authorUsername: string | null;
    authorName: string | null;
    /** Chat or note text; for a roll, its label (may be null). */
    text: string | null;
    rollExpression: string | null;
    rollTotal: number | null;
    /** e.g. "2d20kh1 [~3~, 17] + 5"; a die wrapped in ~ was dropped. */
    rollBreakdown: string | null;
    createdAt: string;
}

export interface LiveStateResponse {
    /** Null when no live session is running. */
    session: LiveSessionResponse | null;
    /** Oldest first. */
    messages: LiveMessageResponse[];
}

export interface LiveEvent {
    type: "STARTED" | "ENDED" | "MESSAGE";
    campaignId: number;
    session: LiveSessionResponse | null;
    message: LiveMessageResponse | null;
}

export interface LiveCommandHelp {
    command: string;
    example: string;
    description: string;
    gmOnly?: boolean;
}

export const LIVE_COMMANDS: LiveCommandHelp[] = [
    { command: "/roll", example: "/roll 1d20+5 Perception", description: "Roll dice for the whole table. /r works too." },
    { command: "/gmroll", example: "/gmroll 1d20 Stealth", description: "Roll where only the GM (and you) can see it. /gr works too." },
    { command: "/note", example: "/note I don't trust Halia", description: "A private note only you can ever read." },
    { command: "/pubnote", example: "/pubnote We bought 50 ft of rope", description: "A note for the table, added to the session summary." },
    { command: "/dmnote", example: "/dmnote Glasstaff knows they're coming", description: "GM only: added to this session's GM notes.", gmOnly: true },
    { command: "/help", example: "/help", description: "Show this list." }
];

export const DICE_HELP = "Dice: 1d20+5, 2d6+1d4-1, d% (d100), 2d20kh1 (advantage), 2d20kl1 (disadvantage), 4d6kh3.";
