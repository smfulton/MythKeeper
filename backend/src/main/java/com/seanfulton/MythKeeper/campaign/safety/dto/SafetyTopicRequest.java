package com.seanfulton.MythKeeper.campaign.safety.dto;

import com.seanfulton.MythKeeper.campaign.safety.entity.SafetyKind;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SafetyTopicRequest(
        @NotNull(message = "Choose a line or a veil") SafetyKind kind,
        @NotBlank(message = "Write what it is about")
        @Size(max = 200, message = "Must be 200 characters or fewer") String text
) {}
