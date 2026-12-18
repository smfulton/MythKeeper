package com.seanfulton.MythKeeper.campaign.live.dto;

import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/** A measurement from one map point to another (fractions; the end may lie off the map). */
public record MeasureRequest(
        @NotNull @PublicId(CampaignMap.class) Long mapId,
        @NotNull MeasureShape shape,
        @NotNull @DecimalMin("0") @DecimalMax("1") Double x,
        @NotNull @DecimalMin("0") @DecimalMax("1") Double y,
        @NotNull @DecimalMin("-2") @DecimalMax("3") Double toX,
        @NotNull @DecimalMin("-2") @DecimalMax("3") Double toY
) {}
