package com.seanfulton.MythKeeper.campaign.schedule.dto;

import java.time.Instant;
import java.util.List;

public record ScheduledSessionResponse(
        String id,
        String title,
        Instant startsAt,
        int durationMinutes,
        String place,
        String notes,
        List<MemberAnswerResponse> answers
) {}
