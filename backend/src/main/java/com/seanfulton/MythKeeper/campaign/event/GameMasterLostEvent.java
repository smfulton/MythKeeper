package com.seanfulton.MythKeeper.campaign.event;

/** A DM was removed, left or became a player. Published inside the same transaction. */
public record GameMasterLostEvent(Long campaignId) {}
