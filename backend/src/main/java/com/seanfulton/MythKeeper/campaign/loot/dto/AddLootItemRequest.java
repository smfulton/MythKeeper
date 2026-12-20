package com.seanfulton.MythKeeper.campaign.loot.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code gmNotes} is only for GMs. */
public record AddLootItemRequest(
        @NotNull(message = "Choose where it goes") LootHolder holder,
        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must be 100 characters or fewer") String name,
        @NotNull(message = "Say how many")
        @Min(value = 1, message = "Add at least 1")
        @Max(value = 1_000_000, message = "Add at most 1,000,000") Long quantity,
        @Size(max = 1000, message = "Notes must be 1,000 characters or fewer") String notes,
        @Size(max = 1000, message = "GM notes must be 1,000 characters or fewer") String gmNotes
) {}
