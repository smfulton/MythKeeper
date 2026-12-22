package com.seanfulton.MythKeeper.campaign.screen.dto;

/**
 * The table screen as the GMs set it up.
 *
 * @param code goes into the link; null while the screen is switched off
 * @param handoutId the handout it shows over the map, or null
 * @param watching how many screens are connected now
 */
public record TableScreenResponse(
        String code,
        boolean initiative,
        boolean dice,
        boolean followTurn,
        boolean curtain,
        String handoutId,
        int watching
) {}
