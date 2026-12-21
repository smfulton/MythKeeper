package com.seanfulton.MythKeeper.campaign.advancement.dto;

import java.util.List;

import com.seanfulton.MythKeeper.campaign.advancement.entity.AdvancementAward.Kind;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * XP or levels for some characters. {@code split} (XP only): {@code amount} is shared evenly, and what
 * doesn't divide is dropped; otherwise each gets {@code amount}.
 */
public record AwardRequest(
        @NotNull(message = "Choose XP or levels") Kind kind,
        @NotNull(message = "Say how much") @Min(value = 1, message = "Award at least 1")
        @Max(value = 1_000_000_000L, message = "That is too much at once") Long amount,
        boolean split,
        @Size(max = 500, message = "The reason must be 500 characters or fewer") String reason,
        @NotEmpty(message = "Choose who gets it") @Size(max = 100, message = "Too many characters")
        List<@NotNull(message = "Choose who gets it") @Valid Recipient> characters
) {

    public record Recipient(@NotNull(message = "Choose who gets it") @PublicId(PlayerCharacter.class) Long characterId) {}
}
