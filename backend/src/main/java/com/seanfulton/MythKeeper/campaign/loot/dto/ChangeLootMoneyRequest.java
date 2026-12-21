package com.seanfulton.MythKeeper.campaign.loot.dto;

import com.seanfulton.MythKeeper.campaign.loot.entity.LootCurrency;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Adds (positive) or spends (negative). */
public record ChangeLootMoneyRequest(
        @NotNull(message = "Say whose money") LootHolder holder,
        @NotNull(message = "Choose a currency") @PublicId(LootCurrency.class) Long currencyId,
        @NotNull(message = "Say how much")
        @Min(value = -1_000_000_000, message = "Change at most 1,000,000,000 at a time")
        @Max(value = 1_000_000_000, message = "Change at most 1,000,000,000 at a time") Long change
) {}
