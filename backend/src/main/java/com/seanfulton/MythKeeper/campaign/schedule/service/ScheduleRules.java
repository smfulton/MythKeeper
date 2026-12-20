package com.seanfulton.MythKeeper.campaign.schedule.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;

import lombok.RequiredArgsConstructor;

/** What planned sessions and polls share: which dates are allowed, tidying texts, and telling the table. */
@Component
@RequiredArgsConstructor
class ScheduleRules {

    static final int MAX_DAYS_AHEAD = 730;

    private final Clock clock;

    private final ApplicationEventPublisher events;

    Instant now() {
        return clock.instant();
    }

    /** To the minute, as people plan; the same date sent twice is then also the same instant. */
    static Instant toMinute(Instant date) {
        return date.truncatedTo(ChronoUnit.MINUTES);
    }

    void requireAhead(Instant date) {
        if (!date.isAfter(now())) {
            throw new BadRequestException("Choose a date and time in the future");
        }
        if (date.isAfter(now().plus(MAX_DAYS_AHEAD, ChronoUnit.DAYS))) {
            throw new BadRequestException("Choose a date within the next two years");
        }
    }

    static String oneLine(String text) {
        return text.strip().replaceAll("\\s+", " ");
    }

    static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    /** Carries nothing: the page loads the schedule again. */
    void tellTable(Campaign campaign) {
        events.publishEvent(LiveDelivery.toTable(new LiveEvent(LiveEvent.Type.SCHEDULE_CHANGED, campaign.getPublicId(), null, null)));
    }
}
