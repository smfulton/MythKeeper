package com.seanfulton.MythKeeper.campaign.screen.service;

import java.util.List;
import java.util.Optional;

import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveMessageResponse;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveAudience;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessageKind;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MapTokenResponse;

/**
 * What a table screen gets of the live events: only what it draws, and no usernames, since whoever has the
 * link can read it all. New kinds of events stay away until they are added here.
 */
public final class ScreenView {

    private ScreenView() {}

    /** Empty when the screen has nothing to do with it. */
    public static Optional<LiveEvent> of(LiveEvent event) {
        return Optional.ofNullable(switch (event.type()) {
            case STARTED, ENDED, MAP_CHANGED, FOG_CHANGED, COMBAT_CHANGED, TOKEN_REMOVED, SCREEN_CHANGED -> event;
            case TOKEN_ADDED, TOKEN_MOVED, TOKEN_UPDATED ->
                    LiveEvent.tokens(event.type(), event.campaignId(), event.mapId(), tokens(event.tokens()));
            // Without drawings only the players' switch changed, and nobody draws on the screen.
            case DRAWINGS_CHANGED -> event.drawings() == null ? null
                    : LiveEvent.drawings(event.campaignId(), event.mapId(), event.drawings().withoutUsernames());
            case PING, MEASURE, VIEW -> LiveEvent.signal(event.type(), event.campaignId(), event.signal().withoutUsername());
            case MESSAGE -> isPublicRoll(event.message())
                    ? new LiveEvent(event.type(), event.campaignId(), null, event.message().withoutUsernames()) : null;
            default -> null;
        });
    }

    public static List<MapTokenResponse> tokens(List<MapTokenResponse> tokens) {
        return tokens.stream().map(MapTokenResponse::withoutOwner).toList();
    }

    /** Other chat never goes to the screen. */
    private static boolean isPublicRoll(LiveMessageResponse message) {
        return message.audience() == LiveAudience.TABLE && message.rollDetail() != null
                && (message.kind() == LiveMessageKind.ROLL || message.kind() == LiveMessageKind.CHAT || message.kind() == LiveMessageKind.EMOTE);
    }
}
