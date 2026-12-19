package com.seanfulton.MythKeeper.campaign.map.dto;

import java.time.LocalDateTime;

import com.seanfulton.MythKeeper.campaign.map.fog.MapFog;

/** A map's details. The picture is at GET /campaigns/{campaignId}/maps/{id}/image. */
public record CampaignMapResponse(
        String id,
        String campaignId,
        String name,
        String contentType,
        long sizeBytes,
        int width,
        int height,
        String locationId,
        String locationName,
        String createdByName,
        /** Null when the map has no grid. */
        MapGrid grid,
        MapFog fog,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
