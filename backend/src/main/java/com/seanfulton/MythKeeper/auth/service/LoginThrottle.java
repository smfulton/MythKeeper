package com.seanfulton.MythKeeper.auth.service;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.common.exception.TooManyRequestsException;

import lombok.extern.slf4j.Slf4j;

/**
 * Slows down password guessing. After {@code perAccount} wrong passwords for one username within the window,
 * that username can't sign in (not even with the right password) until the oldest of them leaves the window;
 * after {@code perAddress} from one address, nothing can from there. A username is counted whether or not it
 * exists, so being refused says nothing about accounts. A forgotten password can still be reset by email.
 */
@Slf4j
@Service
public class LoginThrottle {

    static final Duration WINDOW = Duration.ofMinutes(15);

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final int perAccount;
    private final int perAddress;

    LoginThrottle(JdbcTemplate jdbc, Clock clock,
            @Value("${app.auth.login-failures-per-account:5}") int perAccount,
            @Value("${app.auth.login-failures-per-address:30}") int perAddress) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.perAccount = perAccount;
        this.perAddress = perAddress;
    }

    /** Refuses with 429 and when to try again, before the password is even looked at. */
    public void check(String username, String address) {
        Instant now = clock.instant();
        Timestamp since = Timestamp.from(now.minus(WINDOW));
        Instant free = until("username_key", key(username), perAccount, since);
        Instant addressFree = until("address", address(address), perAddress, since);
        if (addressFree != null && (free == null || addressFree.isAfter(free))) {
            free = addressFree;
        }
        if (free != null) {
            long seconds = Math.max(1, Duration.between(now, free).toSeconds());
            long minutes = (seconds + 59) / 60;
            throw new TooManyRequestsException("Too many failed sign-ins. Try again in " + minutes
                    + (minutes == 1 ? " minute" : " minutes") + ", or reset your password.", seconds);
        }
    }

    /** When the {@code limit}-th newest failure leaves the window, if there are that many in it; else null. */
    private Instant until(String column, String value, int limit, Timestamp since) {
        return jdbc.query("select failed_at from login_failure where " + column + " = ? and failed_at > ? "
                        + "order by failed_at desc offset ? limit 1",
                (row, index) -> row.getTimestamp(1).toInstant().plus(WINDOW),
                value, since, limit - 1).stream().findFirst().orElse(null);
    }

    /** In its own transaction: the sign-in's is rolled back by the refusal that follows. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void failed(String username, String address) {
        jdbc.update("insert into login_failure (username_key, address, failed_at) values (?, ?, ?)",
                key(username), address(address), Timestamp.from(clock.instant()));
    }

    /** A sign-in that worked: its username starts afresh. The address keeps its count. */
    public void succeeded(String username) {
        jdbc.update("delete from login_failure where username_key = ?", key(username));
    }

    /** Hourly: forget failures older than a day. */
    @Scheduled(cron = "${app.auth.login-failure-cleanup-cron:0 10 * * * *}")
    public void deleteOld() {
        int deleted = jdbc.update("delete from login_failure where failed_at < ?", Timestamp.from(clock.instant().minus(Duration.ofDays(1))));
        if (deleted > 0) {
            log.debug("Deleted {} old login failures", deleted);
        }
    }

    private static String key(String username) {
        String key = username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
        return key.length() > 255 ? key.substring(0, 255) : key;
    }

    private static String address(String address) {
        return address == null || address.isBlank() ? "unknown" : address.length() > 64 ? address.substring(0, 64) : address;
    }
}
