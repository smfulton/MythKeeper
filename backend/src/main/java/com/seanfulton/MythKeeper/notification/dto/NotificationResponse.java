package com.seanfulton.MythKeeper.notification.dto;

import java.time.Instant;

import com.seanfulton.MythKeeper.notification.entity.NotificationKind;

/**
 * One notification as its reader may see it now. Which fields are set depends on the kind:
 * {@code title} the session's, poll's or handout's title, or the name of the character whose turn it is;
 * {@code startsAt} when the session starts; {@code who} wrote or joined; {@code text} the start of the chat line;
 * {@code sessionId} the session log entry that a chat line belongs to, once the live session has ended.
 */
public record NotificationResponse(
        String id,
        NotificationKind kind,
        String campaignId,
        String campaignName,
        Instant createdAt,
        boolean read,
        String title,
        Instant startsAt,
        String who,
        String text,
        String sessionId
) {}
