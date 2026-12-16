package com.seanfulton.MythKeeper.campaign.live.dto;

import java.time.LocalDateTime;

public record LiveSessionResponse(
        Long id,
        Long campaignId,
        Long gameSessionId,
        Integer sessionNumber,
        String sessionTitle,
        String startedByName,
        LocalDateTime startedAt,
        LocalDateTime endedAt,
        /** The map the players see, or null. */
        LiveMapResponse activeMap
) {}
