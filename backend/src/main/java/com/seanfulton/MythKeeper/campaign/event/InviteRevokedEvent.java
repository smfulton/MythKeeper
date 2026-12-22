package com.seanfulton.MythKeeper.campaign.event;

/** Published before the invite is deleted, inside the same transaction. */
public record InviteRevokedEvent(Long campaignId, Long inviteId) {}
