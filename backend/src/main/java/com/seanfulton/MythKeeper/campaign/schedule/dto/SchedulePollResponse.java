package com.seanfulton.MythKeeper.campaign.schedule.dto;

import java.time.Instant;
import java.util.List;

public record SchedulePollResponse(
        String id,
        String title,
        int durationMinutes,
        String place,
        String notes,
        List<Option> options
) {

    public record Option(String id, Instant startsAt, List<MemberAnswerResponse> answers) {}
}
