package com.seanfulton.MythKeeper.campaign.live.dto;

import java.time.LocalDateTime;

import com.seanfulton.MythKeeper.campaign.live.entity.LiveAudience;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessageKind;

/** The same payload goes to everyone allowed to read the message. */
public record LiveMessageResponse(
        Long id,
        Long liveSessionId,
        LiveMessageKind kind,
        LiveAudience audience,
        /** Null for system messages. */
        String authorUsername,
        String authorName,
        String text,
        String rollExpression,
        Integer rollTotal,
        String rollBreakdown,
        LocalDateTime createdAt
) {}
