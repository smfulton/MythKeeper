package com.seanfulton.MythKeeper.campaign.event;

/** Someone joined with an invite code. */
public record MemberJoinedEvent(Long campaignId, Long userId) {}
