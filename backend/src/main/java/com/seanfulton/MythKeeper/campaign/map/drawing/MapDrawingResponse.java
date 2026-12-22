package com.seanfulton.MythKeeper.campaign.map.drawing;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * A drawing as this reader may see it: see {@link DrawingState} for lines, fill and text.
 *
 * @param username who drew it; null when their account is gone, and on the table screen
 * @param version the higher one is newer
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MapDrawingResponse(
        String id,
        String username,
        String name,
        String color,
        double size,
        boolean marker,
        boolean gmOnly,
        List<List<Double>> lines,
        List<List<Double>> fill,
        String text,
        Double x,
        Double y,
        long version
) {
    /** For the table screen. */
    public MapDrawingResponse withoutUsername() {
        return new MapDrawingResponse(id, null, null, color, size, marker, gmOnly, lines, fill, text, x, y, version);
    }
}
