package com.seanfulton.MythKeeper.campaign.live.dto;

import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

/** The map to show the players; null puts the map away. */
public record ShowMapRequest(@PublicId(CampaignMap.class) Long mapId) {}
