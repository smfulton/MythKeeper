package com.seanfulton.MythKeeper.campaign.map.token.dto;

/**
 * The combat on a map. {@code round} is 0 when there is none. {@code turnTokenId} is null when there is
 * none, and for players also while a token they can't see is acting.
 */
public record CombatResponse(String mapId, int round, String turnTokenId) {}
