package com.seanfulton.MythKeeper.campaign.schedule.dto;

import java.time.Instant;

import com.seanfulton.MythKeeper.campaign.schedule.entity.Attendance;

import jakarta.validation.constraints.NotNull;

/** A null answer takes it back. startsAt is the date the member answers for: if it moved meanwhile, they are asked again. */
public record SessionAnswerRequest(
        Attendance answer,
        @NotNull(message = "Say which date you answer for") Instant startsAt
) {}
