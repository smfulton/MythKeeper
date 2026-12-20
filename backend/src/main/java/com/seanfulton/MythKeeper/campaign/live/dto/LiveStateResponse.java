package com.seanfulton.MythKeeper.campaign.live.dto;

import java.util.List;

/**
 * What a member sees when opening the live view: the running session (or null) and recent messages, oldest first.
 * {@code xCardTap} is the last tap of the X-card no GM has closed yet, or null. Always null for players.
 */
public record LiveStateResponse(LiveSessionResponse session, List<LiveMessageResponse> messages, String xCardTap) {}
