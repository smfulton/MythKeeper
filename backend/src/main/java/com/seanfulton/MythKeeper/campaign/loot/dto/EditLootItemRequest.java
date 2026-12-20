package com.seanfulton.MythKeeper.campaign.loot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The texts only: how many there are changes by a difference, so that nobody overwrites a change made meanwhile. */
public record EditLootItemRequest(
        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must be 100 characters or fewer") String name,
        @Size(max = 1000, message = "Notes must be 1,000 characters or fewer") String notes,
        @Size(max = 1000, message = "GM notes must be 1,000 characters or fewer") String gmNotes
) {}
