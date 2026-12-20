package com.seanfulton.MythKeeper.campaign.schedule.dto;

import java.time.Instant;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ScheduledSessionRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 150, message = "Title must be 150 characters or fewer") String title,
        @NotNull(message = "Choose a date and time") Instant startsAt,
        @NotNull(message = "Choose how long it takes")
        @Min(value = 15, message = "A session takes at least 15 minutes")
        @Max(value = 1440, message = "A session takes at most 24 hours") Integer durationMinutes,
        @Size(max = 300, message = "Place must be 300 characters or fewer") String place,
        @Size(max = 2000, message = "Notes must be 2,000 characters or fewer") String notes
) {}
