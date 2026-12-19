package com.seanfulton.MythKeeper.campaign.map.token.dto;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/**
 * Rolls for each of the tokens separately. {@code dice} is an expression such as 1d20+3; without it
 * a character's token rolls what its sheet says, and the others 1d20.
 */
public record RollInitiativeRequest(
        @NotEmpty(message = "Choose who to roll for")
        @Size(max = 100, message = "Roll for at most 100 tokens at once")
        List<String> tokenIds,
        @Size(max = 100, message = "Dice must be 100 characters or fewer")
        String dice
) {}
