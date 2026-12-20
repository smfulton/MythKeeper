package com.seanfulton.MythKeeper.campaign.event;

/** On this map the turn, or who may see it, may have changed. */
public record TurnChangedEvent(Long campaignId, Long mapId) {}
