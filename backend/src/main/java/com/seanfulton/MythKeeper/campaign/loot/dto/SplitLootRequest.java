package com.seanfulton.MythKeeper.campaign.loot.dto;

import java.util.List;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootCurrency;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** How much of the stash's money to split evenly, and between whom. What doesn't divide stays in the stash. */
public record SplitLootRequest(
        @NotEmpty(message = "Choose what to split") @Size(max = 10, message = "Too many currencies")
        List<@NotNull(message = "Choose what to split") @Valid Amount> money,
        @NotEmpty(message = "Choose who gets a share") @Size(max = 100, message = "Too many characters")
        List<@NotNull(message = "Choose who gets a share") @Valid Share> between
) {

    public record Amount(
            @NotNull(message = "Choose a currency") @PublicId(LootCurrency.class) Long currencyId,
            @NotNull(message = "Say how much") @Min(value = 1, message = "Split at least 1") Long amount) {}

    public record Share(@NotNull(message = "Choose who gets a share") @PublicId(PlayerCharacter.class) Long characterId) {}
}
