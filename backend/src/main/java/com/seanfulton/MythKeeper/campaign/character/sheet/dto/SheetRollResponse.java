package com.seanfulton.MythKeeper.campaign.character.sheet.dto;

import com.seanfulton.MythKeeper.campaign.live.dto.LiveMessageResponse;

/**
 * A roll from a sheet, as it is in the live chat.
 *
 * @param critical the roll was an attack and, by the template's rule, a critical hit
 */
public record SheetRollResponse(LiveMessageResponse message, boolean critical) {}
