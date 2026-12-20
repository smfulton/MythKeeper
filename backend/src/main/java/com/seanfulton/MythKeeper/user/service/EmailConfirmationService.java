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
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.TooManyRequestsException;
import com.seanfulton.MythKeeper.common.mail.Mailer;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

/**
 * Shows that an address belongs to the user, by a code sent there. Anyone can register with any address, so
 * until then nothing about their campaigns is sent to it, and only a few codes a day.
 */
@Service
public class EmailConfirmationService {

    static final Duration VALID = Duration.ofMinutes(30);

    static final Duration PAUSE = Duration.ofMinutes(1);

    static final int MAX_PER_DAY = 5;

    static final int MAX_ATTEMPTS = 5;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    private final Mailer mailer;
    private final TransactionTemplate transaction;
    private final Clock clock;

    EmailConfirmationService(UserRepository users, JdbcTemplate jdbc, PasswordEncoder encoder, Mailer mailer,
            PlatformTransactionManager transactionManager, Clock clock) {
        this.users = users;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.mailer = mailer;
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    private record Code(String hash, Instant expiresAt, int attempts, Instant sentAt, int sentCount, Instant countedSince) {}

    /** {@code browserZone} is kept if the account has no time zone yet; one the server doesn't know is ignored. */
    public void sendCode(String username, String browserZone) {
        if (!mailer.isEnabled()) {
            throw new ConflictException("This server doesn't send email");
        }
        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        String hash = encoder.encode(code);
        String address = transaction.execute(status -> {
            User user = lock(username);
            if (user.getEmailConfirmedAt() != null) {
                throw new ConflictException("Your email address is already confirmed");
            }
            if (user.getTimeZone() == null && TimeZones.isKnown(browserZone)) {
                user.setTimeZone(browserZone);
            }
            store(user, hash);
            return user.getEmail();
        });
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
        String problem = transaction.execute(status -> check(lock(username), code.replaceAll("\\s", "")));
        if (problem != null) {
            throw new BadRequestException(problem);
        }
    }

    private String check(User user, String typed) {
        if (user.getEmailConfirmedAt() != null) {
            return null;
        }
        Code code = find(user);
        if (code == null || code.attempts() >= MAX_ATTEMPTS || !code.expiresAt().isAfter(clock.instant())) {
            return "That code no longer works. Ask for a new one";
        }
        if (!encoder.matches(typed, code.hash())) {
            jdbc.update("update email_code set attempts = attempts + 1 where user_id = ?", user.getId());
            return "That code is not right";
        }
        user.setEmailConfirmedAt(clock.instant());
        jdbc.update("delete from email_code where user_id = ?", user.getId());
        return null;
    }

    private void store(User user, String hash) {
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
                insert into email_code (user_id, code_hash, expires_at, attempts, sent_at, sent_count, counted_since)
                values (?, ?, ?, 0, ?, ?, ?)
                on conflict (user_id) do update set code_hash = excluded.code_hash, expires_at = excluded.expires_at, attempts = 0,
                    sent_at = excluded.sent_at, sent_count = excluded.sent_count, counted_since = excluded.counted_since
                """,
                user.getId(), hash, Timestamp.from(now.plus(VALID)), Timestamp.from(now),
                sameDay ? before.sentCount() + 1 : 1, Timestamp.from(sameDay ? before.countedSince() : now));
    }

    private Code find(User user) {
        List<Code> codes = jdbc.query(
                "select code_hash, expires_at, attempts, sent_at, sent_count, counted_since from email_code where user_id = ?",
                (row, index) -> new Code(row.getString(1), row.getTimestamp(2).toInstant(), row.getInt(3),
                        row.getTimestamp(4).toInstant(), row.getInt(5), row.getTimestamp(6).toInstant()),
                user.getId());
        return codes.isEmpty() ? null : codes.getFirst();
    }

    /** One try at a time, so that many at once can't get past the limits. */
    private User lock(String username) {
        return users.lockByUsername(username).orElseThrow();
    }
}
