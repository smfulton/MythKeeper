package com.seanfulton.MythKeeper.campaign.loot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The name of a currency (up to 30 characters) or a treasure. */
public record LootNameRequest(
        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must be 100 characters or fewer") String name
) {}
