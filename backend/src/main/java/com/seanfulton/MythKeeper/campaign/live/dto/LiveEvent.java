package com.seanfulton.MythKeeper.campaign.live.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MapTokenResponse;

/**
 * Pushed over the WebSocket. STARTED, ENDED and MAP_CHANGED carry the session (MAP_CHANGED: its new
 * activeMap, which may be null); MESSAGE carries one message. Token events carry the map and the
 * tokens as this reader may see them (TOKEN_ADDED, TOKEN_MOVED, TOKEN_UPDATED) or the ids that are
 * gone for this reader (TOKEN_REMOVED: deleted, or hidden from players).
 * PING and VIEW carry a signal (a point on a map, not stored).
 * Table events go to /topic/campaigns/{id}/live, everything else to each allowed user's /user/queue/live.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LiveEvent(
        Type type,
        String campaignId,
        LiveSessionResponse session,
        LiveMessageResponse message,
        String mapId,
        List<MapTokenResponse> tokens,
        List<String> removedTokenIds,
        LiveSignal signal
) {

    public LiveEvent(Type type, String campaignId, LiveSessionResponse session, LiveMessageResponse message) {
        this(type, campaignId, session, message, null, null, null, null);
    }

    public static LiveEvent tokens(Type type, String campaignId, String mapId, List<MapTokenResponse> tokens) {
        return new LiveEvent(type, campaignId, null, null, mapId, tokens, null, null);
    }

    public static LiveEvent removed(String campaignId, String mapId, List<String> ids) {
        return new LiveEvent(Type.TOKEN_REMOVED, campaignId, null, null, mapId, null, ids, null);
    }

    public static LiveEvent signal(Type type, String campaignId, LiveSignal signal) {
        return new LiveEvent(type, campaignId, null, null, signal.mapId(), null, null, signal);
    }

    public enum Type {
        STARTED,
        ENDED,
        MESSAGE,
        MAP_CHANGED,
        TOKEN_ADDED,
        TOKEN_MOVED,
        TOKEN_UPDATED,
        TOKEN_REMOVED,
        /** The campaign's characters changed (claimed, released, edited, ...): load them again. */
        CHARACTERS_CHANGED,
        PING,
        VIEW
    }
}
