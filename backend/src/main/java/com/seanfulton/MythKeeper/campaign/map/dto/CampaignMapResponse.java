package com.seanfulton.MythKeeper.campaign.map.dto;

import java.time.LocalDateTime;

/** A map's details. The picture is at GET /campaigns/{campaignId}/maps/{id}/image. */
public record CampaignMapResponse(
        Long id,
        Long campaignId,
        String name,
        String contentType,
        long sizeBytes,
        int width,
        int height,
        Long locationId,
        String locationName,
        String createdByName,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
