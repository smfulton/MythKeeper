package com.seanfulton.MythKeeper.campaign.advancement.dto;

import com.seanfulton.MythKeeper.campaign.entity.Advancement;

import jakarta.validation.constraints.NotNull;

public record AdvancementModeRequest(@NotNull(message = "Choose XP or milestones") Advancement mode) {}
