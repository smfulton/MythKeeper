package com.seanfulton.MythKeeper.campaign.live.dto;

/**
 * A draft of a session log entry's summary, made from the /pubnote lines played under it. Nothing
 * is saved: the GM edits it in the form.
 */
public record SessionRecapResponse(
        /** Empty when no public notes were written. */
        String draft,
        int noteCount,
        /** The summary saved right now, which the draft would replace; the notes up to here are in the draft. */
        String currentSummary
) {}
