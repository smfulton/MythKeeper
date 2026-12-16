package com.seanfulton.MythKeeper.campaign.live.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/**
 * The GM's view: the map point in the middle of their screen (fractions 0..1) and the zoom as a
 * multiple of "fit to screen", so it means the same on every screen size.
 */
public record ViewRequest(
        @NotNull Long mapId,
        @NotNull @DecimalMin("0") @DecimalMax("1") Double x,
        @NotNull @DecimalMin("0") @DecimalMax("1") Double y,
        @NotNull @DecimalMin("0.25") @DecimalMax("32") Double zoom
) {}
