package com.seanfulton.MythKeeper.campaign.loot.dto;

import com.seanfulton.MythKeeper.campaign.loot.entity.LootCurrency;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record MoveLootMoneyRequest(
        @NotNull(message = "Say whose money") LootHolder from,
        @NotNull(message = "Choose who gets it") LootHolder to,
        @NotNull(message = "Choose a currency") @PublicId(LootCurrency.class) Long currencyId,
        @NotNull(message = "Say how much")
        @Min(value = 1, message = "Move at least 1") Long amount
) {}
