package com.seanfulton.MythKeeper.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.mail.Mailer;
import com.seanfulton.MythKeeper.notification.service.NotificationQueue;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

import lombok.extern.slf4j.Slf4j;

/**
 * "Forgot my password": a link to the account's address that sets a new one, once, within 30 minutes. Asking
 * answers the same whether or not the address has an account, and the email goes out after the answer, so
 * neither the answer nor its timing tells who uses MythKeeper. Setting the password signs out every device.
 */
@Slf4j
@Service
public class PasswordResetService {

    static final Duration VALID = Duration.ofMinutes(30);

    static final Duration PAUSE = Duration.ofMinutes(1);

    static final int MAX_PER_DAY = 5;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    private final RefreshTokenService refreshTokens;
    private final Mailer mailer;
    private final NotificationQueue queue;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final String frontendUrl;

    PasswordResetService(UserRepository users, JdbcTemplate jdbc, PasswordEncoder encoder, RefreshTokenService refreshTokens,
            Mailer mailer, NotificationQueue queue, PlatformTransactionManager transactionManager, Clock clock,
            @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.users = users;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.refreshTokens = refreshTokens;
        this.mailer = mailer;
        this.queue = queue;
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    private record Sent(Instant sentAt, int sentCount, Instant countedSince) {}

    /** Always the same answer; the link is sent later, if the address has an account and it may get another today. */
    public void requestLink(String email) {
        if (!mailer.isEnabled()) {
            throw new ConflictException("This server doesn't send email, so passwords can't be reset by email. Ask whoever runs it");
        }
        String address = email.strip();
        queue.add(() -> users.findAllByEmailIgnoreCase(address).forEach(this::send));
    }

    /** Runs on the queue, in its transaction. */
    private void send(User user) {
        User locked = users.lockByUsername(user.getUsername()).orElse(null);
        if (locked == null || !locked.isEnabled()) {
            return;
        }
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        if (!store(locked, hash(token))) {
            return;
        }
        try {
            mailer.send(locked.getEmail(), "Reset your MythKeeper password", """
                    Hello %s,

                    Someone asked to reset the password of your MythKeeper account, %s. To choose a new one, open this link within 30 minutes:

                    %s/reset-password#token=%s

                    It works once. Every device signed in to your account will be signed out.

                    If you didn't ask for it, you can ignore this email: your password stays as it is.
                    """.formatted(locked.getDisplayName().isBlank() ? locked.getUsername() : locked.getDisplayName(),
                    locked.getUsername(), frontendUrl, token));
        } catch (MailException ex) {
            log.warn("Could not send a password reset email: {}", ex.getMessage());
        }
    }

    /** False, sending nothing, within a minute of the last link or after a day's worth. */
    private boolean store(User user, String tokenHash) {
        Instant now = clock.instant();
        List<Sent> before = jdbc.query("select sent_at, sent_count, counted_since from password_reset where user_id = ?",
                (row, index) -> new Sent(row.getTimestamp(1).toInstant(), row.getInt(2), row.getTimestamp(3).toInstant()),
                user.getId());
        Sent last = before.isEmpty() ? null : before.getFirst();
        boolean sameDay = last != null && last.countedSince().plus(Duration.ofDays(1)).isAfter(now);
        if (last != null && last.sentAt().plus(PAUSE).isAfter(now) || sameDay && last.sentCount() >= MAX_PER_DAY) {
            return false;
        }
        jdbc.update("""
                insert into password_reset (user_id, token_hash, expires_at, sent_at, sent_count, counted_since)
                values (?, ?, ?, ?, ?, ?)
                on conflict (user_id) do update set token_hash = excluded.token_hash, expires_at = excluded.expires_at,
                    sent_at = excluded.sent_at, sent_count = excluded.sent_count, counted_since = excluded.counted_since
                """,
                user.getId(), tokenHash, Timestamp.from(now.plus(VALID)), Timestamp.from(now),
                sameDay ? last.sentCount() + 1 : 1, Timestamp.from(sameDay ? last.countedSince() : now));
        return true;
    }

    /**
     * Sets the new password if the link still works, and uses the link up. The address got the link, so it is
     * confirmed too. Every sign-in ends; the caller signs in again.
     */
    public void reset(String token, String newPassword) {
        PasswordPolicy.requireWithinMaxLength(newPassword);
        String encoded = encoder.encode(newPassword);
        String tokenHash = hash(token.strip());
        boolean done = Boolean.TRUE.equals(transaction.execute(status -> {
            List<Long> ids = jdbc.queryForList(
                    "delete from password_reset where token_hash = ? and expires_at > ? returning user_id",
                    Long.class, tokenHash, Timestamp.from(clock.instant()));
            if (ids.isEmpty()) {
                return false;
            }
            User user = users.findById(ids.getFirst()).orElse(null);
            if (user == null || !user.isEnabled()) {
                return false;
            }
            user.setPasswordHash(encoded);
            if (user.getEmailConfirmedAt() == null) {
                user.setEmailConfirmedAt(clock.instant());
            }
            users.save(user);
            refreshTokens.revokeAll(user);
            return true;
        }));
        if (!done) {
            throw new BadRequestException("This link no longer works. Ask for a new one");
        }
    }

    /** The token is random and long, so a fast hash is enough; only the hash is stored. */
    static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
