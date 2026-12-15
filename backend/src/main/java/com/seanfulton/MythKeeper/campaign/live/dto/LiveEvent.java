package com.seanfulton.MythKeeper.campaign.live.dto;

/**
 * Pushed over the WebSocket. STARTED and ENDED carry the session; MESSAGE carries one message.
 * Table events go to /topic/campaigns/{id}/live, everything else to each allowed user's /user/queue/live.
 */
public record LiveEvent(Type type, Long campaignId, LiveSessionResponse session, LiveMessageResponse message) {

    public enum Type {
        STARTED,
        ENDED,
        MESSAGE
    }
}
