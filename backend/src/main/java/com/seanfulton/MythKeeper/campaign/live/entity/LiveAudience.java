package com.seanfulton.MythKeeper.campaign.live.entity;

public enum LiveAudience {
    /** Every member of the campaign. */
    TABLE,
    /** The owner and DMs, plus the author. */
    GM,
    /** Only the author: not even the DM. */
    AUTHOR,
    /** The author and one recipient: not even the DM. */
    WHISPER
}
