package com.seanfulton.MythKeeper.campaign.loot.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** More (positive) or fewer (negative) of an item; none left removes it. {@code holder}: who had it on the screen. */
public record ChangeLootItemRequest(
        @NotNull(message = "Say who has it") LootHolder holder,
        @NotNull(message = "Say how many")
        @Min(value = -1_000_000, message = "Change at most 1,000,000 at a time")
        @Max(value = 1_000_000, message = "Change at most 1,000,000 at a time") Long change
) {}
