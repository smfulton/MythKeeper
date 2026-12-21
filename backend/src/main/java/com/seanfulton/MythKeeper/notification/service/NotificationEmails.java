package com.seanfulton.MythKeeper.notification.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.seanfulton.MythKeeper.common.mail.Mailer;
import com.seanfulton.MythKeeper.notification.dto.NotificationResponse;
import com.seanfulton.MythKeeper.notification.entity.Notification;
import com.seanfulton.MythKeeper.notification.entity.NotificationCategory;
import com.seanfulton.MythKeeper.notification.entity.NotificationLevel;
import com.seanfulton.MythKeeper.notification.repository.NotificationPreferences;
import com.seanfulton.MythKeeper.notification.repository.NotificationRepository;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

import lombok.extern.slf4j.Slf4j;

/**
 * Emails about what is still unread a few minutes later, at most one to a person every ten minutes, with
 * everything that is due in it. Whether its reader may see it and still wants it by email is looked up just before.
 * One is marked as sent before it goes out, so a crash in between can lose an email but never send it twice.
 */
@Slf4j
@Component
public class NotificationEmails {

    static final Duration PAUSE = Duration.ofMinutes(10);

    /** After an outage of the mail server, what is older than this isn't worth an email any more. */
    static final Duration TOO_OLD = Duration.ofHours(12);

    static final int ATTEMPTS = 3;

    private final NotificationRepository repository;
    private final NotificationReader reader;
    private final NotificationPreferences preferences;
    private final UserRepository users;
    private final Mailer mailer;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final NotificationEmailText texts;

    NotificationEmails(
            NotificationRepository repository, NotificationReader reader, NotificationPreferences preferences,
            UserRepository users, Mailer mailer, PlatformTransactionManager transactionManager, Clock clock,
            @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.repository = repository;
        this.reader = reader;
        this.preferences = preferences;
        this.users = users;
        this.mailer = mailer;
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock;
        this.texts = new NotificationEmailText(frontendUrl);
    }

    private record Email(String to, NotificationEmailText.Content content, List<Long> about) {}

    void sendDue() {
        if (!mailer.isEnabled()) {
            return;
        }
        for (Long userId : repository.findUsersWithEmailDue(clock.instant())) {
            try {
                Email email = transaction.execute(status -> prepare(userId));
                if (email != null) {
                    send(email);
                }
            } catch (RuntimeException ex) {
                log.error("Could not prepare a notification email", ex);
            }
        }
    }

    private void send(Email email) {
        try {
            mailer.send(email.to(), email.content().subject(), email.content().text());
        } catch (MailException ex) {
            // Without the address or the text: neither belongs in a log.
            log.warn("The mail server did not take a notification email ({})", ex.getClass().getSimpleName());
            transaction.executeWithoutResult(status -> tryAgainLater(email.about()));
        }
    }

    /** Null when there is nothing to send, or not yet. */
    private Email prepare(Long userId) {
        Instant now = clock.instant();
        User user = users.findById(userId).orElseThrow();
        List<Notification> due = repository.lockEmailDue(userId, now);
        if (repository.findLastEmailedAt(userId).filter(last -> last.plus(PAUSE).isAfter(now)).isPresent()) {
            return null;
        }
        due.forEach(notification -> notification.setEmailDueAt(null));
        if (due.isEmpty() || !user.isEnabled() || user.getEmailConfirmedAt() == null) {
            return null;
        }
        Map<NotificationCategory, NotificationLevel> levels = preferences.of(userId);
        List<Long> about = new ArrayList<>();
        List<NotificationResponse> included = new ArrayList<>();
        reader.read(user, due).forEach((notification, response) -> {
            boolean wanted = levels.get(notification.getKind().getCategory()) == NotificationLevel.EMAIL;
            boolean late = notification.getCreatedAt().plus(TOO_OLD).isBefore(now)
                    || (response.startsAt() != null && !response.startsAt().isAfter(now));
            if (notification.getReadAt() == null && wanted && !late) {
                notification.setEmailedAt(now);
                about.add(notification.getId());
                included.add(response);
            }
        });
        return included.isEmpty() ? null : new Email(user.getEmail(), texts.of(included, user.getTimeZone()), about);
    }

    private void tryAgainLater(List<Long> ids) {
        for (Notification notification : repository.findAllById(ids)) {
            notification.setEmailedAt(null);
            notification.setEmailAttempts(notification.getEmailAttempts() + 1);
            if (notification.getEmailAttempts() < ATTEMPTS) {
                notification.setEmailDueAt(clock.instant().plus(PAUSE));
            }
        }
    }
}
