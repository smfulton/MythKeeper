package com.seanfulton.MythKeeper.campaign.live.dto;

import com.seanfulton.MythKeeper.campaign.map.dto.MapGrid;
import com.seanfulton.MythKeeper.campaign.map.fog.MapFog;

/**
 * The map shown to the table: enough to draw it. The picture is at
 * GET /campaigns/{campaignId}/maps/{id}/image, which players may open while it is shown.
 */
public record LiveMapResponse(String id, String name, int width, int height, MapGrid grid, MapFog fog) {}
