package com.seanfulton.MythKeeper.campaign.map.drawing;

import java.util.List;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Rubs out what is under the eraser.
 *
 * @param points its way: x, y, x, y, ... as fractions of the map
 * @param radius a fraction of the map's width
 * @param onlyMine a GM's eraser also takes other people's drawings, unless this is set; a player's never does
 */
public record EraseDrawingsRequest(
        @NotNull @Size(min = 2, max = 400, message = "That stroke is too long") List<@NotNull @DecimalMin("0") @DecimalMax("1") Double> points,
        @NotNull @DecimalMin("0.0005") @DecimalMax("0.2") Double radius,
        Boolean onlyMine
) {}
