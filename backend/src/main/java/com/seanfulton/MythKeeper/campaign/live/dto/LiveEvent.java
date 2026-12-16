package com.seanfulton.MythKeeper.campaign.live.dto;

/**
 * Pushed over the WebSocket. STARTED, ENDED and MAP_CHANGED carry the session (MAP_CHANGED: its new
 * activeMap, which may be null); MESSAGE carries one message.
 * Table events go to /topic/campaigns/{id}/live, everything else to each allowed user's /user/queue/live.
 */
public record LiveEvent(Type type, Long campaignId, LiveSessionResponse session, LiveMessageResponse message) {

    public enum Type {
        STARTED,
        ENDED,
        MESSAGE,
        MAP_CHANGED
    }
}
