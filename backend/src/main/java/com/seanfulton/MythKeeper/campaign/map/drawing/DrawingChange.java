package com.seanfulton.MythKeeper.campaign.map.drawing;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * What changed: drawings that are new or look different, and those that are gone for this reader.
 *
 * @param canUndo only in the answer to whoever changed it, as canRedo
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DrawingChange(List<MapDrawingResponse> drawings, List<Gone> removed, Boolean canUndo, Boolean canRedo) {

    public record Gone(String id, long version) {}

    /** For the table screen. */
    public DrawingChange withoutUsernames() {
        return new DrawingChange(drawings.stream().map(MapDrawingResponse::withoutUsername).toList(), removed, null, null);
    }

    boolean isEmpty() {
        return drawings.isEmpty() && removed.isEmpty();
    }
}
