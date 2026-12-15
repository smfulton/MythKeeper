package com.seanfulton.MythKeeper.campaign.live.entity;

public enum LiveMessageKind {
    /** Plain chat to the table. */
    CHAT,
    /** A dice roll: /roll (table) or /gmroll (GM). */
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
