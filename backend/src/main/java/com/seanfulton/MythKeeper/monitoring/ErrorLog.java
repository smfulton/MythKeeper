package com.seanfulton.MythKeeper.monitoring;

import java.security.SecureRandom;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.seanfulton.MythKeeper.monitoring.dto.ErrorGroupResponse;

import lombok.extern.slf4j.Slf4j;

/** Remembers what went wrong for 30 days, each time under a short code that a person can pass on. */
@Slf4j
@Service
public class ErrorLog {

    static final Duration KEEP = Duration.ofDays(30);

    /** Anyone can report a browser error, so what they can fill is limited. */
    static final int MAX_BROWSER_GROUPS = 500;

    private static final int MAX_LISTED = 100;

    /** No 0/O or 1/I: codes are read aloud and typed. */
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 8;
    private static final SecureRandom RANDOM = new SecureRandom();

    private static final String SELECT = """
            select g.*, count(e.code) as times, count(e.code) filter (where e.happened_at > ?) as today
            from error_group g join error_event e on e.fingerprint = g.fingerprint
            """;

    private static final RowMapper<ErrorGroupResponse> GROUP = (row, index) -> new ErrorGroupResponse(
            row.getString("fingerprint"), row.getString("source"), row.getString("place"), row.getString("title"), row.getString("detail"),
            row.getInt("times"), row.getInt("today"), row.getTimestamp("first_at").toInstant(), row.getTimestamp("last_at").toInstant());

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final Clock clock;

    ErrorLog(JdbcTemplate jdbc, PlatformTransactionManager transactionManager, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
        // Of its own: the one that failed is rolled back.
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** A new code, "K7P29QXA"; shown with a dash in the middle. */
    public static String newCode() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        }
        return code.toString();
    }

    public static String shown(String code) {
        return code.substring(0, 4) + "-" + code.substring(4);
    }

    /** Something failed on the server. {@code place}: which address or job, without ids. Never throws. */
    public void server(Throwable error, String place, String code) {
        if (isNoConnection(error)) {
            return; // storing it would only wait for a connection as well; it is in the server's log
        }
        store(ErrorReport.ofServer(error, place), code);
    }

    /** Something failed in someone's browser. Never throws. */
    void browser(String type, String message, String stack, String page, String code) {
        ErrorReport report = ErrorReport.ofBrowser(type, message, stack, page);
        // The log has it even when the table is full.
        log.warn("Browser error {} on {}: {}", shown(code), report.place(), report.title());
        store(report, code);
    }

    private void store(ErrorReport report, String code) {
        try {
            transaction.executeWithoutResult(status -> {
                Timestamp now = Timestamp.from(clock.instant());
                if (jdbc.update("update error_group set last_at = ?, detail = ? where fingerprint = ?", now, report.detail(), report.fingerprint()) == 0) {
                    if (report.source().equals(ErrorReport.BROWSER) && browserGroups() >= MAX_BROWSER_GROUPS) {
                        return;
                    }
                    jdbc.update("insert into error_group (fingerprint, source, place, title, detail, first_at, last_at) "
                                    + "values (?, ?, ?, ?, ?, ?, ?) on conflict (fingerprint) do update set last_at = excluded.last_at",
                            report.fingerprint(), report.source(), report.place(), report.title(), report.detail(), now, now);
                }
                jdbc.update("insert into error_event (code, fingerprint, happened_at) values (?, ?, ?)", code, report.fingerprint(), now);
            });
        } catch (RuntimeException ex) {
            log.warn("Could not store error {} ({})", shown(code), ex.getClass().getSimpleName());
        }
    }

    private int browserGroups() {
        return jdbc.queryForObject("select count(*) from error_group where source = ?", Integer.class, ErrorReport.BROWSER);
    }

    /** The latest first. */
    List<ErrorGroupResponse> recent() {
        return jdbc.query(SELECT + " group by g.fingerprint order by g.last_at desc limit " + MAX_LISTED, GROUP, yesterday());
    }

    int lastDay() {
        return jdbc.queryForObject("select count(*) from error_event where happened_at > ?", Integer.class, yesterday());
    }

    record Found(Instant happenedAt, ErrorGroupResponse error) {}

    /** By the code someone was shown, typed in any case, with or without its dash. */
    Optional<Found> byCode(String typed) {
        String code = typed.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        return jdbc.query("select fingerprint, happened_at from error_event where code = ?",
                        (row, index) -> new Found(row.getTimestamp("happened_at").toInstant(),
                                jdbc.query(SELECT + " where g.fingerprint = ? group by g.fingerprint", GROUP, yesterday(), row.getString("fingerprint")).getFirst()),
                        code)
                .stream().findFirst();
    }

    /** Dealt with: it comes back if it happens again. */
    void delete(String fingerprint) {
        jdbc.update("delete from error_group where fingerprint = ?", fingerprint);
    }

    @Scheduled(cron = "${app.errors.cleanup-cron:0 20 4 * * *}")
    void deleteOld() {
        Timestamp before = Timestamp.from(clock.instant().minus(KEEP));
        transaction.executeWithoutResult(status -> {
            jdbc.update("delete from error_event where happened_at < ?", before);
            jdbc.update("delete from error_group where last_at < ?", before);
        });
    }

    private Timestamp yesterday() {
        return Timestamp.from(clock.instant().minus(Duration.ofDays(1)));
    }

    private static boolean isNoConnection(Throwable error) {
        int depth = 0;
        for (Throwable cause = error; cause != null && depth < 10; cause = cause.getCause(), depth++) {
            if (cause instanceof SQLTransientConnectionException
                    || cause instanceof SQLException sql && sql.getSQLState() != null && sql.getSQLState().startsWith("08")) {
                return true;
            }
        }
        return false;
    }
}
