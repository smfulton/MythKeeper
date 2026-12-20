package com.seanfulton.MythKeeper.campaign.event;

/** A chat line that may be meant for someone: a whisper, or one with an @ in it. */
public record ChatMessagePostedEvent(Long messageId) {}
