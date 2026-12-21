package com.seanfulton.MythKeeper.monitoring;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;

import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.seanfulton.MythKeeper.common.mail.Mailer;
import com.seanfulton.MythKeeper.common.storage.StorageService;
import com.seanfulton.MythKeeper.monitoring.dto.ServerStatusResponse;
import com.seanfulton.MythKeeper.monitoring.dto.ServerStatusResponse.Database;
import com.seanfulton.MythKeeper.monitoring.dto.ServerStatusResponse.Email;
import com.seanfulton.MythKeeper.monitoring.dto.ServerStatusResponse.Storage;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Tries out what the app depends on. */
@Slf4j
@Service
@RequiredArgsConstructor
class ServerStatusService {

    private final ApplicationContext context;
    private final JdbcTemplate jdbc;
    private final StorageService storage;
    private final Mailer mailer;
    private final ErrorLog errors;

    ServerStatusResponse status() {
        return new ServerStatusResponse(Instant.ofEpochMilli(context.getStartupDate()), database(), storage(), errors.lastDay());
    }

    private Database database() {
        long start = System.nanoTime();
        jdbc.queryForObject("select 1", Integer.class);
        long millis = (System.nanoTime() - start) / 1_000_000;
        String version = jdbc.queryForObject("show server_version", String.class);
        Long size = jdbc.queryForObject("select pg_database_size(current_database())", Long.class);
        String migration = jdbc.query("select version from flyway_schema_history where success and version is not null order by installed_rank desc limit 1",
                (row, index) -> row.getString(1)).stream().findFirst().orElse(null);
        return new Database(version, migration, size == null ? 0 : size, millis);
    }

    private Storage storage() {
        String problem = null;
        String key = "status-check/" + UUID.randomUUID() + ".txt";
        byte[] text = "check".getBytes(StandardCharsets.UTF_8);
        try {
            storage.store(key, text);
            if (!Arrays.equals(text, storage.load(key).getContentAsByteArray())) {
                problem = "A test file came back different";
            }
        } catch (Exception ex) {
            log.warn("The file storage check failed", ex);
            problem = "A test file could not be written and read (" + ex.getClass().getSimpleName() + ")";
        } finally {
            storage.delete(key);
        }
        StorageService.Space space = storage.space().orElse(null);
        return new Storage(problem, space == null ? null : space.freeBytes(), space == null ? null : space.totalBytes());
    }

    /** Signs in to the mail server without sending anything. Takes up to 10 seconds when it doesn't answer. */
    Email email() {
        if (!mailer.isEnabled()) {
            return new Email(false, null);
        }
        try {
            mailer.check();
            return new Email(true, null);
        } catch (Exception ex) {
            log.warn("The mail server check failed", ex);
            return new Email(true, "The mail server could not be used (" + ex.getClass().getSimpleName() + ")");
        }
    }
}
