package com.seanfulton.MythKeeper.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.auth.dto.SignedInDevice;
import com.seanfulton.MythKeeper.auth.entity.RefreshToken;
import com.seanfulton.MythKeeper.auth.repository.RefreshTokenRepository;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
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
 *
 * The family's id is also in the access tokens made from it, so ending a sign-in ends those at once
 * ({@link #isLive}).
 */
@Slf4j
@Service
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository repository;

    private final Clock clock;

    private final ApplicationEventPublisher events;

    private final Duration lifetime;

    private final Duration grace;

    public RefreshTokenService(
            RefreshTokenRepository repository,
            Clock clock,
            ApplicationEventPublisher events,
            @Value("${app.auth.refresh-token-days:30}") long lifetimeDays,
            @Value("${app.auth.refresh-grace-seconds:30}") long graceSeconds
    ) {
        this.repository = repository;
        this.clock = clock;
        this.events = events;
        this.lifetime = Duration.ofDays(lifetimeDays);
        this.grace = Duration.ofSeconds(graceSeconds);
    }

    /** The outcome of a refresh. {@code newToken} is null when the browser should keep its cookie. */
    public record Refreshed(User user, String newToken, UUID signIn) {}

    /** A new sign-in: its first refresh token, and its id. */
    public record Issued(String token, UUID signIn) {}

    /** Starts a new sign-in, made from the browser with this User-Agent header (which may be null). */
    @Transactional
    public Issued issue(User user, String userAgent) {
        UUID signIn = UUID.randomUUID();
        return new Issued(create(user, signIn, clock.instant(), DeviceName.from(userAgent)).raw(), signIn);
    }

    /** Swaps a refresh token for its replacement. Throws 401 when it can't be used. */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public Refreshed refresh(String raw, String userAgent) {
        RefreshToken token = find(raw);
        Instant now = clock.instant();

        if (token.isRevoked()) {
            boolean justRotated = token.getReplacedBy() != null
                    && token.getRevokedAt().plus(grace).isAfter(now)
                    && repository.existsByFamilyIdAndRevokedAtIsNull(token.getFamilyId());
            if (justRotated && token.getUser().isEnabled()) {
                return new Refreshed(token.getUser(), null, token.getFamilyId());
            }
            if (token.getReplacedBy() != null) {
                log.warn("Refresh token reused after rotation for user {}; signing that sign-in out", token.getUser().getUsername());
                revokeFamily(token, now);
            }
            throw new UnauthorizedException("Session expired; sign in again");
        }
        if (!token.getExpiresAt().isAfter(now)) {
            throw new UnauthorizedException("Session expired; sign in again");
        }
        if (!token.getUser().isEnabled()) {
            revokeFamily(token, now);
            throw new UnauthorizedException("Account is disabled");
        }

        // The name follows the browser: sign-ins from before names were kept get one here.
        String device = DeviceName.from(userAgent);
        Created next = create(token.getUser(), token.getFamilyId(), token.getSignedInAt(),
                device == null ? token.getDevice() : device);
        token.setRevokedAt(now);
        token.setReplacedBy(next.entity());
        repository.save(token);
        return new Refreshed(token.getUser(), next.raw(), token.getFamilyId());
    }

    /** Signs out the sign-in this token belongs to. Unknown tokens are ignored. */
    @Transactional
    public void revoke(String raw) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        repository.findByTokenHash(hash(raw))
                .ifPresent(token -> revokeFamily(token, clock.instant()));
    }

    /** Signs the user out everywhere. */
    @Transactional
    public void revokeAll(User user) {
        repository.revokeAllForUser(user, null, clock.instant());
        events.publishEvent(new SignedOutEvent(user.getUsername()));
    }

    /** Signs the user out everywhere else, keeping the sign-in this token (if any) belongs to. */
    @Transactional
    public void revokeOthers(User user, String currentRaw) {
        repository.revokeAllForUser(user, signInOf(user, currentRaw), clock.instant());
        events.publishEvent(new SignedOutEvent(user.getUsername()));
    }

    /** Where the user is signed in: the device this token belongs to first, then the last used. */
    @Transactional(readOnly = true)
    public List<SignedInDevice> devices(User user, String currentRaw) {
        UUID current = signInOf(user, currentRaw);
        Set<UUID> seen = new HashSet<>();
        return repository.findLive(user, clock.instant()).stream()
                .filter(token -> seen.add(token.getFamilyId()))
                .map(token -> new SignedInDevice(token.getFamilyId(), token.getDevice(), token.getSignedInAt(),
                        token.getCreatedAt(), token.getFamilyId().equals(current)))
                .sorted((a, b) -> Boolean.compare(b.current(), a.current()))
                .toList();
    }

    /** Signs one of the user's devices out. 404 when it isn't theirs or is signed out already. */
    @Transactional
    public void revokeDevice(User user, UUID signIn) {
        RefreshToken token = repository.findLive(user, clock.instant()).stream()
                .filter(live -> live.getFamilyId().equals(signIn))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("That device is not signed in"));
        revokeFamily(token, clock.instant());
    }

    /** False once the sign-in was ended, by anyone, on any device. */
    @Transactional(readOnly = true)
    public boolean isLive(UUID signIn) {
        return repository.existsByFamilyIdAndRevokedAtIsNull(signIn);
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

    private void revokeFamily(RefreshToken token, Instant now) {
        repository.revokeFamily(token.getFamilyId(), now);
        events.publishEvent(new SignedOutEvent(token.getUser().getUsername()));
    }

    /** The sign-in this token belongs to, if it is the user's; null otherwise. */
    private UUID signInOf(User user, String raw) {
        return raw == null || raw.isBlank() ? null
                : repository.findByTokenHash(hash(raw))
                        .filter(token -> token.getUser().getId().equals(user.getId()))
                        .map(RefreshToken::getFamilyId)
                        .orElse(null);
    }

    private RefreshToken find(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new UnauthorizedException("Not signed in");
        }
        return repository.findByTokenHash(hash(raw))
                .orElseThrow(() -> new UnauthorizedException("Session expired; sign in again"));
    }

    private record Created(RefreshToken entity, String raw) {}

    private Created create(User user, UUID family, Instant signedInAt, String device) {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        Instant now = clock.instant();
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setTokenHash(hash(raw));
        token.setFamilyId(family);
        token.setCreatedAt(now);
        token.setSignedInAt(signedInAt);
        token.setDevice(device);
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
