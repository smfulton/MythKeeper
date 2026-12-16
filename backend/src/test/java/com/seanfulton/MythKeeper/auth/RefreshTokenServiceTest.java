package com.seanfulton.MythKeeper.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.seanfulton.MythKeeper.auth.entity.RefreshToken;
import com.seanfulton.MythKeeper.auth.repository.RefreshTokenRepository;
import com.seanfulton.MythKeeper.auth.service.RefreshTokenService;
import com.seanfulton.MythKeeper.auth.service.RefreshTokenService.Refreshed;
import com.seanfulton.MythKeeper.common.exception.UnauthorizedException;
import com.seanfulton.MythKeeper.user.entity.User;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository repository;

    /** The "table": the mock repository reads and writes this list. */
    private final List<RefreshToken> rows = new ArrayList<>();

    private Instant now = Instant.parse("2026-12-01T12:00:00Z");

    private RefreshTokenService service;

    private User pip;

    private User wren;

    @BeforeEach
    void setUp() {
        Clock clock = new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return now; }
        };
        service = new RefreshTokenService(repository, clock, 30, 30);
        pip = user(1L, "pip");
        wren = user(2L, "wren");

        lenient().when(repository.save(any())).thenAnswer(inv -> {
            RefreshToken token = inv.getArgument(0);
            if (token.getId() == null) {
                token.setId((long) rows.size() + 1);
                rows.add(token);
            }
            return token;
        });
        lenient().when(repository.findByTokenHash(anyString())).thenAnswer(inv ->
                rows.stream().filter(t -> t.getTokenHash().equals(inv.getArgument(0))).findFirst());
        lenient().when(repository.revokeFamily(any(), any())).thenAnswer(inv -> {
            UUID family = inv.getArgument(0);
            rows.stream().filter(t -> t.getFamilyId().equals(family) && !t.isRevoked())
                    .forEach(t -> t.setRevokedAt(inv.getArgument(1)));
            return 0;
        });
        lenient().when(repository.revokeAllForUser(any(), any(), any())).thenAnswer(inv -> {
            User user = inv.getArgument(0);
            UUID keep = inv.getArgument(1);
            rows.stream().filter(t -> t.getUser() == user && !t.isRevoked() && !Objects.equals(t.getFamilyId(), keep))
                    .forEach(t -> t.setRevokedAt(inv.getArgument(2)));
            return 0;
        });
        lenient().when(repository.existsByFamilyIdAndRevokedAtIsNull(any())).thenAnswer(inv ->
                rows.stream().anyMatch(t -> t.getFamilyId().equals(inv.getArgument(0)) && !t.isRevoked()));
    }

    @Test
    void issue_storesOnlyAHash_withA30DayLife() {
        String raw = service.issue(pip);

        RefreshToken row = rows.get(0);
        assertNotEquals(raw, row.getTokenHash());
        assertEquals(64, row.getTokenHash().length());
        assertTrue(raw.length() >= 43, "256 random bits");
        assertEquals(now.plus(Duration.ofDays(30)), row.getExpiresAt());
        assertNotEquals(service.issue(pip), raw, "every token is different");
    }

    @Test
    void refresh_rotates_andTheNewTokenWorks() {
        String first = service.issue(pip);

        Refreshed refreshed = service.refresh(first);

        assertEquals(pip, refreshed.user());
        assertNotNull(refreshed.newToken());
        assertNotEquals(first, refreshed.newToken());
        RefreshToken old = rows.get(0);
        assertTrue(old.isRevoked());
        assertEquals(rows.get(1), old.getReplacedBy());
        assertEquals(old.getFamilyId(), rows.get(1).getFamilyId(), "same sign-in");

        now = now.plus(Duration.ofMinutes(15));
        assertEquals(pip, service.refresh(refreshed.newToken()).user());
    }

    @Test
    void reusingARotatedToken_afterTheGracePeriod_signsTheWholeSignInOut() {
        String first = service.issue(pip);
        String second = service.refresh(first).newToken();

        now = now.plus(Duration.ofMinutes(5));
        assertThrows(UnauthorizedException.class, () -> service.refresh(first));

        // The thief's copy is dead, and so is the real one: both must sign in again.
        assertThrows(UnauthorizedException.class, () -> service.refresh(second));
        assertTrue(rows.stream().allMatch(RefreshToken::isRevoked));
    }

    @Test
    void twoTabsRefreshingAtOnce_bothSucceed_andOnlyOneRotates() {
        String first = service.issue(pip);
        String second = service.refresh(first).newToken();

        now = now.plusSeconds(2);
        Refreshed otherTab = service.refresh(first);

        assertEquals(pip, otherTab.user());
        assertNull(otherTab.newToken(), "the browser keeps the cookie the first tab got");
        assertEquals(2, rows.size());
        assertFalse(rows.get(1).isRevoked());
        assertEquals(pip, service.refresh(second).user());
    }

    @Test
    void graceDoesNotApply_afterSignOut() {
        String first = service.issue(pip);
        String second = service.refresh(first).newToken();
        service.revoke(second);

        now = now.plusSeconds(2);
        assertThrows(UnauthorizedException.class, () -> service.refresh(first));
    }

    @Test
    void expiredToken_isRefused() {
        String raw = service.issue(pip);
        now = now.plus(Duration.ofDays(30));
        assertThrows(UnauthorizedException.class, () -> service.refresh(raw));
    }

    @Test
    void unknownBlankOrMissingToken_isRefused() {
        assertThrows(UnauthorizedException.class, () -> service.refresh("made-up"));
        assertThrows(UnauthorizedException.class, () -> service.refresh(""));
        assertThrows(UnauthorizedException.class, () -> service.refresh(null));
    }

    @Test
    void disabledUser_isRefused_andSignedOut() {
        String raw = service.issue(pip);
        pip.setEnabled(false);

        assertThrows(UnauthorizedException.class, () -> service.refresh(raw));
        assertTrue(rows.get(0).isRevoked());
    }

    @Test
    void revoke_signsOutThatSignInOnly() {
        String phone = service.issue(pip);
        String laptop = service.issue(pip);

        service.revoke(phone);

        assertThrows(UnauthorizedException.class, () -> service.refresh(phone));
        assertEquals(pip, service.refresh(laptop).user());
        service.revoke("not-a-token"); // ignored
        service.revoke(null);
    }

    @Test
    void revokeOthers_keepsThisDevice_andLeavesOtherUsersAlone() {
        String phone = service.issue(pip);
        String laptop = service.issue(pip);
        String wrens = service.issue(wren);

        service.revokeOthers(pip, laptop);

        assertThrows(UnauthorizedException.class, () -> service.refresh(phone));
        assertEquals(pip, service.refresh(laptop).user());
        assertEquals(wren, service.refresh(wrens).user());
    }

    @Test
    void revokeOthers_withSomeoneElsesToken_keepsNothing() {
        String phone = service.issue(pip);
        String wrens = service.issue(wren);

        service.revokeOthers(pip, wrens);

        assertThrows(UnauthorizedException.class, () -> service.refresh(phone));
        assertEquals(Optional.of(wren), Optional.of(service.refresh(wrens).user()));
    }

    private static User user(Long id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setEnabled(true);
        return user;
    }
}
