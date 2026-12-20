package com.seanfulton.MythKeeper.campaign.schedule.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.stream.Stream;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.event.PollOpenedEvent;
import com.seanfulton.MythKeeper.campaign.event.SessionScheduledEvent;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.schedule.entity.SchedulePoll;
import com.seanfulton.MythKeeper.campaign.schedule.entity.ScheduledSession;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.user.entity.User;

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

    /** A day before; for one that is planned later than that an hour before, if there is still an hour. */
    Instant remindAt(Instant startsAt) {
        return Stream.of(startsAt.minus(1, ChronoUnit.DAYS), startsAt.minus(1, ChronoUnit.HOURS))
                .filter(now()::isBefore)
                .findFirst()
                .orElse(null);
    }

    static String oneLine(String text) {
        return text.strip().replaceAll("\\s+", " ");
    }

    static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    /** For the notifications; whoever did it needs none. */
    void tell(ScheduledSession session, SessionScheduledEvent.Change change, User by) {
        events.publishEvent(new SessionScheduledEvent(
                session.getCampaign().getId(), session.getId(), change, session.getTitle(), session.getStartsAt(), by.getId()));
    }

    void tell(SchedulePoll poll, User by) {
        events.publishEvent(new PollOpenedEvent(poll.getCampaign().getId(), poll.getId(), by.getId()));
    }

    /** Carries nothing: the page loads the schedule again. */
    void tellTable(Campaign campaign) {
        events.publishEvent(LiveDelivery.toTable(new LiveEvent(LiveEvent.Type.SCHEDULE_CHANGED, campaign.getPublicId(), null, null)));
    }
}
