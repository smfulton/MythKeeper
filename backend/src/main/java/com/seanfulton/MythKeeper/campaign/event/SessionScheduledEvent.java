package com.seanfulton.MythKeeper.campaign.event;

import java.time.Instant;

/** A session was planned, moved to another date or cancelled. Title and date, because a cancelled one is gone. */
public record SessionScheduledEvent(Long campaignId, Long sessionId, Change change, String title, Instant startsAt, Long byUserId) {

    public enum Change { PLANNED, MOVED, CANCELLED }
}
