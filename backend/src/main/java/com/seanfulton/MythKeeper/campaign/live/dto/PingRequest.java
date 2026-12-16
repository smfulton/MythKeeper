package com.seanfulton.MythKeeper.campaign.live.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/** A point on a map, as fractions (0..1) of its width and height. */
public record PingRequest(
        @NotNull Long mapId,
        @NotNull @DecimalMin("0") @DecimalMax("1") Double x,
        @NotNull @DecimalMin("0") @DecimalMax("1") Double y
) {}
