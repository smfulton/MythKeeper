package com.seanfulton.MythKeeper.campaign.event;

/** A member was removed from a campaign, or left it. Published inside the removing transaction. */
public record MemberRemovedEvent(Long campaignId, String username) {}
