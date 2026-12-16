package com.seanfulton.MythKeeper.campaign.live.entity;

public enum LiveMessageKind {
    /** Plain chat (to the table, or whispered); may hold inline rolls. */
    CHAT,
    /** /me: "Pip draws a sword". */
    EMOTE,
    /** A dice roll: /roll (table), /gmroll (GM) or /selfroll (author only). */
    ROLL,
    /** /note: only the author can ever read it. */
    PRIVATE_NOTE,
    /** /pubnote: shown to the table and added to the session summary. */
    PUBLIC_NOTE,
    /** /dmnote: GM only, added to the session's GM notes. */
    DM_NOTE,
    /** Session started / ended. */
    SYSTEM
}
