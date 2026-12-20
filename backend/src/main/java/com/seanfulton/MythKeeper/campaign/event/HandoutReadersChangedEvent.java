package com.seanfulton.MythKeeper.campaign.event;

import java.util.Set;

/** Who has a handout changed. {@code added}: the usernames of the players who are new to it. */
public record HandoutReadersChangedEvent(Long campaignId, Long handoutId, Set<String> added) {}
