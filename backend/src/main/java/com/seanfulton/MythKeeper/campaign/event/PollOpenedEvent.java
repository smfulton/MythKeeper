package com.seanfulton.MythKeeper.campaign.event;

/** A GM asks which date suits. */
public record PollOpenedEvent(Long campaignId, Long pollId, Long byUserId) {}
