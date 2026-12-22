package com.seanfulton.MythKeeper.campaign.live.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.seanfulton.MythKeeper.campaign.map.drawing.DrawingChange;
import com.seanfulton.MythKeeper.campaign.map.fog.MapFog;
import com.seanfulton.MythKeeper.campaign.map.token.dto.CombatResponse;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MapTokenResponse;

/**
 * Pushed over the WebSocket. STARTED, ENDED and MAP_CHANGED carry the session (MAP_CHANGED: its new
 * activeMap, which may be null); MESSAGE carries one message. Token events carry the map and the
 * tokens as this reader may see them (TOKEN_ADDED, TOKEN_MOVED, TOKEN_UPDATED) or the ids that are
 * gone for this reader (TOKEN_REMOVED: deleted, hidden from players, or in the fog).
 * COMBAT_CHANGED carries the round and whose turn it is, as this reader may see it.
 * FOG_CHANGED carries the map's new fog of war.
 * DRAWINGS_CHANGED carries the map and its drawings that changed or are gone, as this reader may see them; without them,
 * whether players may draw changed: load the drawings again.
 * HANDOUTS_CHANGED and HANDOUT_SHOWN carry only the handout's id: the page loads its handouts again. They go
 * only to the players who have it, or just lost it, and HANDOUTS_CHANGED to the GMs.
 * SAFETY_CHANGED carries nothing: the page loads the lines and veils again.
 * SCHEDULE_CHANGED carries nothing: the page loads the planned sessions and polls again.
 * LOOT_CHANGED carries nothing: the page loads the loot again. It goes only to the GMs when nothing changed for the players.
 * JOURNAL_CHANGED carries nothing: the page loads the journal again. Private entries never cause one.
 * SESSION_ZERO_CHANGED carries nothing: the page loads session zero again.
 * X_CARD goes only to the GMs and carries a random id for this tap: nothing may say who tapped, or when.
 * PING, VIEW and MEASURE carry a signal (a point on a map, not stored).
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
        LiveSignal signal,
        CombatResponse combat,
        MapFog fog,
        String handoutId,
        String tapId,
        DrawingChange drawings
) {

    public LiveEvent(Type type, String campaignId, LiveSessionResponse session, LiveMessageResponse message) {
        this(type, campaignId, session, message, null, null, null, null, null, null, null, null, null);
    }

    public static LiveEvent tokens(Type type, String campaignId, String mapId, List<MapTokenResponse> tokens) {
        return new LiveEvent(type, campaignId, null, null, mapId, tokens, null, null, null, null, null, null, null);
    }

    public static LiveEvent removed(String campaignId, String mapId, List<String> ids) {
        return new LiveEvent(Type.TOKEN_REMOVED, campaignId, null, null, mapId, null, ids, null, null, null, null, null, null);
    }

    public static LiveEvent signal(Type type, String campaignId, LiveSignal signal) {
        return new LiveEvent(type, campaignId, null, null, signal.mapId(), null, null, signal, null, null, null, null, null);
    }

    public static LiveEvent combat(String campaignId, CombatResponse combat) {
        return new LiveEvent(Type.COMBAT_CHANGED, campaignId, null, null, combat.mapId(), null, null, null, combat, null, null, null, null);
    }

    public static LiveEvent fog(String campaignId, String mapId, MapFog fog) {
        return new LiveEvent(Type.FOG_CHANGED, campaignId, null, null, mapId, null, null, null, null, fog, null, null, null);
    }

    public static LiveEvent handout(Type type, String campaignId, String handoutId) {
        return new LiveEvent(type, campaignId, null, null, null, null, null, null, null, null, handoutId, null, null);
    }

    public static LiveEvent xCard(String campaignId, String tapId) {
        return new LiveEvent(Type.X_CARD, campaignId, null, null, null, null, null, null, null, null, null, tapId, null);
    }

    public static LiveEvent drawings(String campaignId, String mapId, DrawingChange drawings) {
        return new LiveEvent(Type.DRAWINGS_CHANGED, campaignId, null, null, mapId, null, null, null, null, null, null, null, drawings);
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
        /** Combat started or ended, or the turn moved on. */
        COMBAT_CHANGED,
        /** The fog of war on a map was turned on or off, or areas were revealed or hidden. */
        FOG_CHANGED,
        /** Someone drew on a map or erased something, or players may (or may not) draw now. */
        DRAWINGS_CHANGED,
        /** The campaign's characters changed (claimed, released, edited, ...): load them again. */
        CHARACTERS_CHANGED,
        /** A handout this reader has, or had until now, changed. */
        HANDOUTS_CHANGED,
        /** A GM shows this reader a handout: open it. */
        HANDOUT_SHOWN,
        /** A line or veil was added, changed or deleted. */
        SAFETY_CHANGED,
        /** A session was planned, changed or cancelled, a poll changed, or someone answered. */
        SCHEDULE_CHANGED,
        /** The loot changed, as this reader may see it. */
        LOOT_CHANGED,
        /** A shared journal entry was written, changed, deleted or made private: load the journal again. */
        JOURNAL_CHANGED,
        /** Session zero was written or changed, or someone accepted it: load it again. */
        SESSION_ZERO_CHANGED,
        /** The table screen shows something else, or was switched on or off: load it again. To the GMs and the screen. */
        SCREEN_CHANGED,
        /** Someone tapped the X-card (to the GMs only). */
        X_CARD,
        PING,
        VIEW,
        /** Someone measured a distance or an area. */
        MEASURE
    }
}
