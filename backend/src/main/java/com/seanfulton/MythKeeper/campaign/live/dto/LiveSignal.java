package com.seanfulton.MythKeeper.campaign.live.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * A ping or the GM's "look here": a point on a map and who sent it. Not stored. zoom is set only
 * for a view (a multiple of "fit to screen"); shape, toX and toY only for a measurement. gmOnly is true
 * when players did not get it, though they see the map.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LiveSignal(String mapId, double x, double y, Double zoom, String username, String name,
                         MeasureShape shape, Double toX, Double toY, Boolean gmOnly) {

    public LiveSignal(String mapId, double x, double y, Double zoom, String username, String name) {
        this(mapId, x, y, zoom, username, name, null, null, null, null);
    }

    /** For the table screen: the name says who it is. */
    public LiveSignal withoutUsername() {
        return new LiveSignal(mapId, x, y, zoom, name, name, shape, toX, toY, gmOnly);
    }
}
