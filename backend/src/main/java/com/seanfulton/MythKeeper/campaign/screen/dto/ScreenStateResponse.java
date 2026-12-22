package com.seanfulton.MythKeeper.campaign.screen.dto;

import java.util.List;

import com.seanfulton.MythKeeper.campaign.live.dto.LiveMapResponse;
import com.seanfulton.MythKeeper.campaign.map.drawing.MapDrawingResponse;
import com.seanfulton.MythKeeper.campaign.map.token.dto.CombatResponse;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MapTokenResponse;

/**
 * Everything a table screen shows, as a player without a character would see it.
 *
 * @param live a session is running
 * @param map the map shown to the table, or null
 * @param combat null when there is no map, or the campaign doesn't use initiative
 * @param inviteCode the invite to show as a QR code, or null
 */
public record ScreenStateResponse(
        String campaignId,
        String campaignName,
        boolean initiative,
        boolean dice,
        boolean followTurn,
        boolean curtain,
        boolean live,
        LiveMapResponse map,
        List<MapTokenResponse> tokens,
        List<MapDrawingResponse> drawings,
        CombatResponse combat,
        ScreenHandout handout,
        String inviteCode
) {
    /** @param imageId its picture is at /screen/handout/image/{imageId}; null without one */
    public record ScreenHandout(String title, String body, String imageId) {}
}
