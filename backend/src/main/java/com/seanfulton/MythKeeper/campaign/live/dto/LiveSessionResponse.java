package com.seanfulton.MythKeeper.campaign.live.dto;

import java.time.LocalDateTime;

public record LiveSessionResponse(
        String id,
        String campaignId,
        String gameSessionId,
        Integer sessionNumber,
        String sessionTitle,
        String startedByName,
        LocalDateTime startedAt,
        LocalDateTime endedAt,
        /** The map the players see, or null. */
        LiveMapResponse activeMap
) {}
