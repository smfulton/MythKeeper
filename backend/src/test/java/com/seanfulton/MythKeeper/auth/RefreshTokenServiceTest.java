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

    private static final String FIREFOX = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0";

    private final List<Object> events = new ArrayList<>();

    private User pip;

    private User wren;

    @BeforeEach
    void setUp() {
        Clock clock = new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return now; }
        };
        service = new RefreshTokenService(repository, clock, events::add, 30, 30);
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
        String raw = service.issue(pip, FIREFOX).token();

        RefreshToken row = rows.get(0);
        assertNotEquals(raw, row.getTokenHash());
        assertEquals(64, row.getTokenHash().length());
        assertTrue(raw.length() >= 43, "256 random bits");
        assertEquals(now.plus(Duration.ofDays(30)), row.getExpiresAt());
        assertNotEquals(service.issue(pip, FIREFOX).token(), raw, "every token is different");
    }

    @Test
    void refresh_rotates_andTheNewTokenWorks() {
        String first = service.issue(pip, FIREFOX).token();

        Refreshed refreshed = service.refresh(first, FIREFOX);

        assertEquals(pip, refreshed.user());
        assertNotNull(refreshed.newToken());
        assertNotEquals(first, refreshed.newToken());
        RefreshToken old = rows.get(0);
        assertTrue(old.isRevoked());
        assertEquals(rows.get(1), old.getReplacedBy());
        assertEquals(old.getFamilyId(), rows.get(1).getFamilyId(), "same sign-in");

        now = now.plus(Duration.ofMinutes(15));
        assertEquals(pip, service.refresh(refreshed.newToken(), FIREFOX).user());
    }

    @Test
    void reusingARotatedToken_afterTheGracePeriod_signsTheWholeSignInOut() {
        String first = service.issue(pip, FIREFOX).token();
        String second = service.refresh(first, FIREFOX).newToken();

        now = now.plus(Duration.ofMinutes(5));
        assertThrows(UnauthorizedException.class, () -> service.refresh(first, FIREFOX));

        // The thief's copy is dead, and so is the real one: both must sign in again.
        assertThrows(UnauthorizedException.class, () -> service.refresh(second, FIREFOX));
        assertTrue(rows.stream().allMatch(RefreshToken::isRevoked));
    }

    @Test
    void twoTabsRefreshingAtOnce_bothSucceed_andOnlyOneRotates() {
        String first = service.issue(pip, FIREFOX).token();
        String second = service.refresh(first, FIREFOX).newToken();

        now = now.plusSeconds(2);
        Refreshed otherTab = service.refresh(first, FIREFOX);

        assertEquals(pip, otherTab.user());
        assertNull(otherTab.newToken(), "the browser keeps the cookie the first tab got");
        assertEquals(2, rows.size());
        assertFalse(rows.get(1).isRevoked());
        assertEquals(pip, service.refresh(second, FIREFOX).user());
    }

    @Test
    void graceDoesNotApply_afterSignOut() {
        String first = service.issue(pip, FIREFOX).token();
        String second = service.refresh(first, FIREFOX).newToken();
        service.revoke(second);

        now = now.plusSeconds(2);
        assertThrows(UnauthorizedException.class, () -> service.refresh(first, FIREFOX));
    }

    @Test
    void expiredToken_isRefused() {
        String raw = service.issue(pip, FIREFOX).token();
        now = now.plus(Duration.ofDays(30));
        assertThrows(UnauthorizedException.class, () -> service.refresh(raw, FIREFOX));
    }

    @Test
    void unknownBlankOrMissingToken_isRefused() {
        assertThrows(UnauthorizedException.class, () -> service.refresh("made-up", FIREFOX));
        assertThrows(UnauthorizedException.class, () -> service.refresh("", FIREFOX));
        assertThrows(UnauthorizedException.class, () -> service.refresh(null, FIREFOX));
    }

    @Test
    void disabledUser_isRefused_andSignedOut() {
        String raw = service.issue(pip, FIREFOX).token();
        pip.setEnabled(false);

        assertThrows(UnauthorizedException.class, () -> service.refresh(raw, FIREFOX));
        assertTrue(rows.get(0).isRevoked());
    }

    @Test
    void revoke_signsOutThatSignInOnly() {
        String phone = service.issue(pip, FIREFOX).token();
        String laptop = service.issue(pip, FIREFOX).token();

        service.revoke(phone);

        assertThrows(UnauthorizedException.class, () -> service.refresh(phone, FIREFOX));
        assertEquals(pip, service.refresh(laptop, FIREFOX).user());
        service.revoke("not-a-token"); // ignored
        service.revoke(null);
    }

    @Test
    void revokeOthers_keepsThisDevice_andLeavesOtherUsersAlone() {
        String phone = service.issue(pip, FIREFOX).token();
        String laptop = service.issue(pip, FIREFOX).token();
        String wrens = service.issue(wren, FIREFOX).token();

        service.revokeOthers(pip, laptop);

        assertThrows(UnauthorizedException.class, () -> service.refresh(phone, FIREFOX));
        assertEquals(pip, service.refresh(laptop, FIREFOX).user());
        assertEquals(wren, service.refresh(wrens, FIREFOX).user());
    }

    @Test
    void revokeOthers_withSomeoneElsesToken_keepsNothing() {
        String phone = service.issue(pip, FIREFOX).token();
        String wrens = service.issue(wren, FIREFOX).token();

        service.revokeOthers(pip, wrens);

        assertThrows(UnauthorizedException.class, () -> service.refresh(phone, FIREFOX));
        assertEquals(Optional.of(wren), Optional.of(service.refresh(wrens, FIREFOX).user()));
    }

    @Test
    void rotation_keepsWhenTheSignInBegan_andItsName() {
        Instant began = now;
        String first = service.issue(pip, FIREFOX).token();
        now = now.plus(Duration.ofHours(3));

        service.refresh(first, null);

        assertEquals("Firefox on Windows", rows.get(1).getDevice());
        assertEquals(began, rows.get(1).getSignedInAt());
        assertEquals(now, rows.get(1).getCreatedAt());
        assertTrue(events.isEmpty(), "renewing is not signing out");
    }

    @Test
    void deviceNames_sayTheBrowserAndTheSystem() {
        assertEquals("Edge on Windows", deviceNamed("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36 Edg/143.0.0.0"));
        assertEquals("Chrome on Android", deviceNamed("Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Mobile Safari/537.36"));
        assertEquals("Safari on iPhone", deviceNamed("Mozilla/5.0 (iPhone; CPU iPhone OS 18_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.5 Mobile/15E148 Safari/604.1"));
        assertEquals("Safari on Mac", deviceNamed("Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.5 Safari/605.1.15"));
        assertNull(deviceNamed("curl/8.9"));
        assertNull(deviceNamed(null));
    }

    private String deviceNamed(String userAgent) {
        service.issue(pip, userAgent);
        return rows.get(rows.size() - 1).getDevice();
    }

    private static User user(Long id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setEnabled(true);
        return user;
    }
}
