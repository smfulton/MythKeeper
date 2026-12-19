package com.seanfulton.MythKeeper.campaign.character.sheet.dto;

import com.seanfulton.MythKeeper.campaign.live.dto.LiveMessageResponse;
import com.seanfulton.MythKeeper.dice.DiceRoll;

/**
 * A roll from a sheet.
 *
 * @param message  as it is in the live chat; null when no live session is running
 * @param label    what was rolled
 * @param critical the roll was an attack and, by the template's rule, a critical hit
 * @param sheet    with what the roll changed; null when it changed nothing
 */
public record SheetRollResponse(
        LiveMessageResponse message, String label, DiceRoll roll, boolean critical, SheetResponse sheet) {}
