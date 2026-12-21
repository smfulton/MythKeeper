package com.seanfulton.MythKeeper.notification.service;

import java.time.Clock;
import java.time.Duration;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.seanfulton.MythKeeper.campaign.schedule.entity.Attendance;
import com.seanfulton.MythKeeper.campaign.schedule.repository.ScheduledSessionAnswerRepository;
import com.seanfulton.MythKeeper.campaign.schedule.repository.ScheduledSessionRepository;
import com.seanfulton.MythKeeper.notification.repository.NotificationRepository;

import lombok.extern.slf4j.Slf4j;

/**
 * Looks every minute for what is due. All of it is in the database (remind_at, email_due_at), so a restart
 * loses nothing, and a reminder and the mark that it was given are saved together, so none comes twice.
 */
@Slf4j
@Component
public class NotificationJobs {

    static final Duration KEEP = Duration.ofDays(60);

    private final ScheduledSessionRepository sessions;
    private final ScheduledSessionAnswerRepository answers;
    private final NotificationRepository notifications;
    private final NotificationEvents maker;
    private final NotificationEmails emails;
    private final TransactionTemplate transaction;
    private final Clock clock;

    NotificationJobs(
            ScheduledSessionRepository sessions, ScheduledSessionAnswerRepository answers, NotificationRepository notifications,
            NotificationEvents maker, NotificationEmails emails, PlatformTransactionManager transactionManager, Clock clock) {
        this.sessions = sessions;
        this.answers = answers;
        this.notifications = notifications;
        this.maker = maker;
        this.emails = emails;
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.notifications.interval:PT1M}", initialDelayString = "${app.notifications.interval:PT1M}")
    public void everyMinute() {
        remind();
        emails.sendDue();
    }

    @Scheduled(cron = "${app.notifications.cleanup-cron:0 45 3 * * *}")
    public void deleteOld() {
        Integer deleted = transaction.execute(status -> notifications.deleteOld(clock.instant().minus(KEEP)));
        log.debug("Deleted {} old notifications", deleted);
    }

    /** One transaction each: a session that can't be reminded of now is tried again, and holds up no other. */
    void remind() {
        for (Long id : sessions.findIdsToRemind(clock.instant())) {
            try {
                transaction.executeWithoutResult(status -> remindOf(id));
            } catch (RuntimeException ex) {
                log.error("Could not remind the members of a session; trying again later", ex);
            }
        }
    }

    /** Locked and looked at again: it may have been moved, cancelled or handled by another server since. */
    private void remindOf(Long id) {
        sessions.lockToRemind(id, clock.instant()).ifPresent(session -> {
            Set<Long> notComing = answers.findBySessionIn(Set.of(session)).stream()
                    .filter(answer -> answer.getAnswer() == Attendance.NO)
                    .map(answer -> answer.getUser().getId())
                    .collect(Collectors.toSet());
            session.setRemindAt(null);
            maker.remind(session, notComing);
        });
    }
}
