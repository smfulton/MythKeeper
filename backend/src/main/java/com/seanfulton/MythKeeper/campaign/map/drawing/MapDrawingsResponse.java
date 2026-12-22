package com.seanfulton.MythKeeper.campaign.map.drawing;

import java.util.List;

/** The drawings on a map, the oldest first. @param playersDraw whether players may add to them */
public record MapDrawingsResponse(List<MapDrawingResponse> drawings, boolean playersDraw, boolean canUndo, boolean canRedo) {}
