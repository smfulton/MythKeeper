package com.seanfulton.MythKeeper.campaign.map.fog;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Reveals or hides one area. A RECTANGLE has two points, its corners; a BRUSH stroke has one or more and a
 * {@code radius}, a fraction of the map's width.
 */
public record PaintFogRequest(
        @NotNull Boolean reveal,
        @NotNull Shape shape,
        @NotEmpty @Size(max = 500, message = "That stroke is too long") List<@NotNull @Valid FogPoint> points,
        @DecimalMin("0.001") @DecimalMax("0.5") Double radius
) {
    public enum Shape {
        RECTANGLE,
        BRUSH
    }
}
