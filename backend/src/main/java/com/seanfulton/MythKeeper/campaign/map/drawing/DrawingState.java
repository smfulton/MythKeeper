package com.seanfulton.MythKeeper.campaign.map.drawing;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * What a drawing consists of. All places are fractions (0..1) of the map's width and height.
 *
 * @param lines each a row of x, y, x, y, ...; a single point is a dot
 * @param fill closed outlines, the same way; where two overlap is a hole
 * @param text instead of lines and fill: words that start at x, y (the middle of their height)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DrawingState(List<List<Double>> lines, List<List<Double>> fill, String text, Double x, Double y) {

    static DrawingState of(List<List<Double>> lines, List<List<Double>> fill) {
        return new DrawingState(lines, fill, null, null, null);
    }

    boolean isEmpty() {
        return text == null && lines.isEmpty() && fill.isEmpty();
    }
}
