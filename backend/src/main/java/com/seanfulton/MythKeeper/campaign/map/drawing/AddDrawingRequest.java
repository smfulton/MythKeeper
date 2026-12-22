package com.seanfulton.MythKeeper.campaign.map.drawing;

import java.util.List;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * A new drawing: lines and fills, or a text at x, y (see {@link DrawingState}).
 *
 * @param size how thick, or how high a text is, as a fraction of the map's width
 * @param gmOnly only GMs may set it
 */
public record AddDrawingRequest(
        @NotNull @Pattern(regexp = "#[0-9a-fA-F]{6}", message = "Pick a color") String color,
        @NotNull @DecimalMin("0.0005") @DecimalMax("0.2") Double size,
        Boolean marker,
        Boolean gmOnly,
        @Size(max = 20, message = "Too many lines in one drawing") List<@NotNull List<@NotNull @DecimalMin("0") @DecimalMax("1") Double>> lines,
        @Size(max = 5, message = "Too many areas in one drawing") List<@NotNull List<@NotNull @DecimalMin("0") @DecimalMax("1") Double>> fill,
        @Size(max = 100, message = "A text on the map can have 100 characters") String text,
        @DecimalMin("0") @DecimalMax("1") Double x,
        @DecimalMin("0") @DecimalMax("1") Double y
) {}
