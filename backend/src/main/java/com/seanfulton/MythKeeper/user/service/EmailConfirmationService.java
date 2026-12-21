package com.seanfulton.MythKeeper.user.service;

import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.TooManyRequestsException;
import com.seanfulton.MythKeeper.common.mail.Mailer;
import com.seanfulton.MythKeeper.notification.service.NotificationQueue;
import com.seanfulton.MythKeeper.user.dto.EmailStatusResponse;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

import lombok.extern.slf4j.Slf4j;

/**
 * Shows that an address belongs to the user, by a code sent there. Anyone can register with any address, so
 * until then nothing about their campaigns is sent to it, and only a few codes a day.
 *
 * Changing the address works the same way: the code goes to the new one, and the account keeps the old one until
 * it is typed in, so a typo locks nobody out. One code works at a time, for either purpose.
 */
@Slf4j
@Service
public class EmailConfirmationService {

    static final Duration VALID = Duration.ofMinutes(30);

    static final Duration PAUSE = Duration.ofMinutes(1);

    static final int MAX_PER_DAY = 5;

    static final int MAX_ATTEMPTS = 5;

    private static final String NO_LONGER_WORKS = "That code no longer works. Ask for a new one";

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    private final Mailer mailer;
    private final NotificationQueue queue;
    private final TransactionTemplate transaction;
    private final Clock clock;

    EmailConfirmationService(UserRepository users, JdbcTemplate jdbc, PasswordEncoder encoder, Mailer mailer, NotificationQueue queue,
            PlatformTransactionManager transactionManager, Clock clock) {
        this.users = users;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.mailer = mailer;
        this.queue = queue;
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    private record Code(String hash, Instant expiresAt, int attempts, Instant sentAt, int sentCount, Instant countedSince, String newEmail) {}

    /** {@code browserZone} is kept if the account has no time zone yet; one the server doesn't know is ignored. */
    public void sendCode(String username, String browserZone) {
        requireMail();
        String code = newCode();
        String hash = encoder.encode(code);
        String address = transaction.execute(status -> {
            User user = lock(username);
            if (user.getEmailConfirmedAt() != null) {
                throw new ConflictException("Your email address is already confirmed");
            }
            if (user.getTimeZone() == null && TimeZones.isKnown(browserZone)) {
                user.setTimeZone(browserZone);
            }
            store(user, hash, null);
            return user.getEmail();
        });
        send(address, code);
    }

    /** Sends a code to the new address; {@link #confirmChange} then makes it the account's. */
    public void requestChange(String username, String password, String typed) {
        requireMail();
        String newEmail = typed.strip();
        String code = newCode();
        String hash = encoder.encode(code);
        transaction.executeWithoutResult(status -> {
            User user = lock(username);
            if (!encoder.matches(password, user.getPasswordHash())) {
                throw new BadRequestException("Your password is incorrect");
            }
            if (newEmail.equals(user.getEmail())) {
                throw new BadRequestException("That is your address already");
            }
            requireFree(newEmail, user);
            store(user, hash, newEmail);
        });
        send(newEmail, code);
    }

    /** Makes the new address the account's, if the code is right, and lets a confirmed old address know. */
    public void confirmChange(String username, String code) {
        String problem = transaction.execute(status -> {
            User user = lock(username);
            Code sent = find(user);
            if (sent == null || sent.newEmail() == null) {
                return NO_LONGER_WORKS;
            }
            String wrong = tryCode(user, sent, code);
            if (wrong != null) {
                return wrong;
            }
            requireFree(sent.newEmail(), user);

            String oldEmail = user.getEmail();
            boolean tellOld = user.getEmailConfirmedAt() != null;
            user.setEmail(sent.newEmail());
            user.setEmailConfirmedAt(clock.instant());
            // A link to reset the password that went to the old address must not outlive it.
            jdbc.update("delete from password_reset where user_id = ?", user.getId());
            if (tellOld) {
                afterCommit(() -> tellOldAddress(oldEmail, username));
            }
            return null;
        });
        if (problem != null) {
            throw new BadRequestException(problem);
        }
    }

    /** The row stays, for the count of codes sent today. */
    public void cancelChange(String username) {
        transaction.executeWithoutResult(status ->
                jdbc.update("update email_code set new_email = null, expires_at = ? where user_id = ? and new_email is not null",
                        Timestamp.from(clock.instant()), lock(username).getId()));
    }

    public EmailStatusResponse status(String username) {
        User user = users.findByUsername(username).orElseThrow();
        Code code = find(user);
        return new EmailStatusResponse(user.getEmail(), user.getEmailConfirmedAt() != null, mailer.isEnabled(),
                code != null && works(code) ? code.newEmail() : null);
    }

    /** Nightly: codes nobody used, with the new addresses in them, once they no longer count towards a day's worth. */
    @Scheduled(cron = "${app.auth.email-code-cleanup-cron:0 45 3 * * *}")
    public void deleteOld() {
        jdbc.update("delete from email_code where sent_at < ?", Timestamp.from(clock.instant().minus(Duration.ofDays(1))));
    }

    private void requireMail() {
        if (!mailer.isEnabled()) {
            throw new ConflictException("This server doesn't send email");
        }
    }

    private static String newCode() {
        return String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
    }

    private void requireFree(String email, User user) {
        if (users.existsByEmailIgnoreCaseAndIdNot(email, user.getId())) {
            throw new ConflictException("Another account uses that address");
        }
    }

    private void afterCommit(Runnable task) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                queue.add(task);
            }
        });
    }

    /** Doesn't say which the new address is: whoever reads this may no longer be the owner. */
    private void tellOldAddress(String oldEmail, String username) {
        try {
            mailer.send(oldEmail, "Your MythKeeper email address was changed", """
                    The email address of your MythKeeper account, %s, was changed. This one is no longer used for it.

                    If that was you, there is nothing to do. If it wasn't, someone knows your password: sign in and change it, \
                    or ask whoever runs this server for help.
                    """.formatted(username));
        } catch (MailException ex) {
            log.warn("Could not tell an old address about its change: {}", ex.getMessage());
        }
    }

    private void send(String address, String code) {
        try {
            mailer.send(address, "Your MythKeeper code: " + code, """
                    %s is your code to confirm this address for MythKeeper. It works for 30 minutes.

                    If you didn't ask for it, you can ignore this email: nothing else will be sent to you.
                    """.formatted(code));
        } catch (MailException ex) {
            throw new ConflictException("The email could not be sent. Please try again later");
        }
    }

    public void confirm(String username, String code) {
        // The count of wrong tries has to be saved, so this only throws afterwards.
        String problem = transaction.execute(status -> check(lock(username), code));
        if (problem != null) {
            throw new BadRequestException(problem);
        }
    }

    private String check(User user, String typed) {
        if (user.getEmailConfirmedAt() != null) {
            return null;
        }
        Code code = find(user);
        // One sent to a new address says nothing about this one.
        if (code == null || code.newEmail() != null) {
            return NO_LONGER_WORKS;
        }
        String wrong = tryCode(user, code, typed);
        if (wrong == null) {
            user.setEmailConfirmedAt(clock.instant());
        }
        return wrong;
    }

    private boolean works(Code code) {
        return code.attempts() < MAX_ATTEMPTS && code.expiresAt().isAfter(clock.instant());
    }

    /** Null if the code is right, which uses it up; otherwise what is wrong, and it counts as a try. */
    private String tryCode(User user, Code code, String typed) {
        if (!works(code)) {
            return NO_LONGER_WORKS;
        }
        if (!encoder.matches(typed.replaceAll("\\s", ""), code.hash())) {
            jdbc.update("update email_code set attempts = attempts + 1 where user_id = ?", user.getId());
            return "That code is not right";
        }
        // Used up, but still counted: changing back and forth must not send any number of codes to strangers.
        jdbc.update("update email_code set new_email = null, expires_at = ?, sent_at = ? where user_id = ?",
                Timestamp.from(clock.instant()), Timestamp.from(code.sentAt().minus(PAUSE)), user.getId());
        return null;
    }

    private void store(User user, String hash, String newEmail) {
        Instant now = clock.instant();
        Code before = find(user);
        boolean sameDay = before != null && before.countedSince().plus(Duration.ofDays(1)).isAfter(now);
        if (before != null && before.sentAt().plus(PAUSE).isAfter(now)) {
            throw new TooManyRequestsException("Wait a minute before asking for another code");
        }
        if (sameDay && before.sentCount() >= MAX_PER_DAY) {
            throw new TooManyRequestsException("You have asked for enough codes today. Try again tomorrow");
        }
        jdbc.update("""
                insert into email_code (user_id, code_hash, expires_at, attempts, sent_at, sent_count, counted_since, new_email)
                values (?, ?, ?, 0, ?, ?, ?, ?)
                on conflict (user_id) do update set code_hash = excluded.code_hash, expires_at = excluded.expires_at, attempts = 0,
                    sent_at = excluded.sent_at, sent_count = excluded.sent_count, counted_since = excluded.counted_since,
                    new_email = excluded.new_email
                """,
                user.getId(), hash, Timestamp.from(now.plus(VALID)), Timestamp.from(now),
                sameDay ? before.sentCount() + 1 : 1, Timestamp.from(sameDay ? before.countedSince() : now), newEmail);
    }

    private Code find(User user) {
        List<Code> codes = jdbc.query(
                "select code_hash, expires_at, attempts, sent_at, sent_count, counted_since, new_email from email_code where user_id = ?",
                (row, index) -> new Code(row.getString(1), row.getTimestamp(2).toInstant(), row.getInt(3),
                        row.getTimestamp(4).toInstant(), row.getInt(5), row.getTimestamp(6).toInstant(), row.getString(7)),
                user.getId());
        return codes.isEmpty() ? null : codes.getFirst();
    }

    /** One try at a time, so that many at once can't get past the limits. */
    private User lock(String username) {
        return users.lockByUsername(username).orElseThrow();
    }
}
