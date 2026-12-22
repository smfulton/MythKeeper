package com.seanfulton.MythKeeper.campaign.screen.dto;

/** What to change; null leaves it as it is. */
public record TableScreenSettingsRequest(Boolean initiative, Boolean dice, Boolean followTurn, Boolean curtain) {}
