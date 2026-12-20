package com.seanfulton.MythKeeper.campaign.loot.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** {@code from}: who had it on the screen. If that has changed, nothing moves. */
public record MoveLootItemRequest(
        @NotNull(message = "Say who has it") LootHolder from,
        @NotNull(message = "Choose who gets it") LootHolder to,
        @NotNull(message = "Say how many")
        @Min(value = 1, message = "Move at least 1") Long quantity
) {}
