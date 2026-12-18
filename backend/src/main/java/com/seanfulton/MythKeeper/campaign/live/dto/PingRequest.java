package com.seanfulton.MythKeeper.campaign.live.dto;

import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/** A point on a map, as fractions (0..1) of its width and height. */
public record PingRequest(
        @NotNull @PublicId(CampaignMap.class) Long mapId,
        @NotNull @DecimalMin("0") @DecimalMax("1") Double x,
        @NotNull @DecimalMin("0") @DecimalMax("1") Double y
) {}
