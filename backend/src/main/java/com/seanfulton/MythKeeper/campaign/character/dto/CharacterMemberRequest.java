package com.seanfulton.MythKeeper.campaign.character.dto;

/** A member to assign a character to, or to reserve it for; null for nobody. */
public record CharacterMemberRequest(String username) {}
