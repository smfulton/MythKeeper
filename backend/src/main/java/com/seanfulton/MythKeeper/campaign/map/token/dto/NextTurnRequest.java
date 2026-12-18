package com.seanfulton.MythKeeper.campaign.map.token.dto;

/** {@code turnTokenId}: whose turn the sender sees. If the turn has moved on already, nothing happens. */
public record NextTurnRequest(String turnTokenId) {}
