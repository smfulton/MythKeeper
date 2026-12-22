package com.seanfulton.MythKeeper.campaign.map.drawing;

/** @param username whose drawings go; null for everyone's (GMs) */
public record ClearDrawingsRequest(String username) {}
