package com.seanfulton.MythKeeper.campaign.live.dto;

import java.util.List;

/** What a member sees when opening the live view: the running session (or null) and recent messages, oldest first. */
public record LiveStateResponse(LiveSessionResponse session, List<LiveMessageResponse> messages) {}
