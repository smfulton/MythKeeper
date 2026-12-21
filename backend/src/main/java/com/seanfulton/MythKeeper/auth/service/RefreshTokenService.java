package com.seanfulton.MythKeeper.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.auth.entity.RefreshToken;
import com.seanfulton.MythKeeper.auth.repository.RefreshTokenRepository;
import com.seanfulton.MythKeeper.common.exception.UnauthorizedException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.extern.slf4j.Slf4j;

/**
 * Refresh tokens: long-lived, random, stored only as a SHA-256 hash, and rotated on every use.
 *
 * A sign-in starts a family. Each refresh revokes the token used and issues its replacement in
 * the same family. Presenting a token that was already rotated means two parties hold it (it was
 * stolen, or copied), so the whole family is revoked and both are signed out. The exception is a
 * short grace period after rotation: two tabs refreshing at the same moment both send the old
 * token, and the second one just gets a new access token while the browser keeps the cookie the
 * first one set.
 */
@Slf4j
@Service
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository repository;

    private final Clock clock;

    private final Duration lifetime;

    private final Duration grace;

    public RefreshTokenService(
            RefreshTokenRepository repository,
            Clock clock,
            @Value("${app.auth.refresh-token-days:30}") long lifetimeDays,
            @Value("${app.auth.refresh-grace-seconds:30}") long graceSeconds
    ) {
        this.repository = repository;
        this.clock = clock;
        this.lifetime = Duration.ofDays(lifetimeDays);
        this.grace = Duration.ofSeconds(graceSeconds);
    }

    /** The outcome of a refresh. {@code newToken} is null when the browser should keep its cookie. */
    public record Refreshed(User user, String newToken) {}

    /** Starts a new sign-in and returns its first refresh token. */
    @Transactional
    public String issue(User user) {
        return create(user, UUID.randomUUID()).raw();
    }

    /** Swaps a refresh token for its replacement. Throws 401 when it can't be used. */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public Refreshed refresh(String raw) {
        RefreshToken token = find(raw);
        Instant now = clock.instant();

        if (token.isRevoked()) {
            boolean justRotated = token.getReplacedBy() != null
                    && token.getRevokedAt().plus(grace).isAfter(now)
                    && repository.existsByFamilyIdAndRevokedAtIsNull(token.getFamilyId());
            if (justRotated && token.getUser().isEnabled()) {
                return new Refreshed(token.getUser(), null);
            }
            if (token.getReplacedBy() != null) {
                log.warn("Refresh token reused after rotation for user {}; signing that sign-in out", token.getUser().getUsername());
                repository.revokeFamily(token.getFamilyId(), now);
            }
            throw new UnauthorizedException("Session expired; sign in again");
        }
        if (!token.getExpiresAt().isAfter(now)) {
            throw new UnauthorizedException("Session expired; sign in again");
        }
        if (!token.getUser().isEnabled()) {
            repository.revokeFamily(token.getFamilyId(), now);
            throw new UnauthorizedException("Account is disabled");
        }

        Created next = create(token.getUser(), token.getFamilyId());
        token.setRevokedAt(now);
        token.setReplacedBy(next.entity());
        repository.save(token);
        return new Refreshed(token.getUser(), next.raw());
    }

    /** Signs out the sign-in this token belongs to. Unknown tokens are ignored. */
    @Transactional
    public void revoke(String raw) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        repository.findByTokenHash(hash(raw))
                .ifPresent(token -> repository.revokeFamily(token.getFamilyId(), clock.instant()));
    }

    /** Signs the user out everywhere. */
    @Transactional
    public void revokeAll(User user) {
        repository.revokeAllForUser(user, null, clock.instant());
    }

    /** Signs the user out everywhere else, keeping the sign-in this token (if any) belongs to. */
    @Transactional
    public void revokeOthers(User user, String currentRaw) {
        UUID keep = currentRaw == null || currentRaw.isBlank() ? null
                : repository.findByTokenHash(hash(currentRaw))
                        .filter(token -> token.getUser().getId().equals(user.getId()))
                        .map(RefreshToken::getFamilyId)
                        .orElse(null);
        repository.revokeAllForUser(user, keep, clock.instant());
    }

    /** Nightly: drop tokens that expired over a week ago (kept a while to recognise reuse). */
    @Scheduled(cron = "${app.auth.refresh-cleanup-cron:0 30 3 * * *}")
    @Transactional
    public void deleteExpired() {
        int deleted = repository.deleteExpiredBefore(clock.instant().minus(Duration.ofDays(7)));
        if (deleted > 0) {
            log.info("Deleted {} expired refresh tokens", deleted);
        }
    }

    public Duration lifetime() {
        return lifetime;
    }

    private RefreshToken find(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new UnauthorizedException("Not signed in");
        }
        return repository.findByTokenHash(hash(raw))
                .orElseThrow(() -> new UnauthorizedException("Session expired; sign in again"));
    }

    private record Created(RefreshToken entity, String raw) {}

    private Created create(User user, UUID family) {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        Instant now = clock.instant();
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setTokenHash(hash(raw));
        token.setFamilyId(family);
        token.setCreatedAt(now);
        token.setExpiresAt(now.plus(lifetime));
        return new Created(repository.save(token), raw);
    }

    static String hash(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }
}
