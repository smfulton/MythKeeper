package com.seanfulton.MythKeeper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

/**
 * The built-in database of the "testdb" profile: a real PostgreSQL that starts and stops with the app,
 * so nothing has to be installed. It is in the test sources, so it is never part of the packaged app.
 * Not H2: the migrations use PL/pgSQL, JSONB and partial indexes.
 */
@Configuration(proxyBeanMethods = false)
@Profile("testdb")
class TestDatabaseConfig {

    /** Without a directory the database is empty at every start and deleted afterwards. */
    @Bean(destroyMethod = "close")
    EmbeddedPostgres embeddedPostgres(@Value("${app.test-db.dir:}") String dir) throws IOException {
        EmbeddedPostgres.Builder builder = EmbeddedPostgres.builder();
        if (!dir.isBlank()) {
            Path data = Path.of(dir).toAbsolutePath();
            stopLeftover(data);
            builder.setDataDirectory(data).setCleanDataDirectory(false);
        }
        return builder.start();
    }

    @Bean
    JdbcConnectionDetails jdbcConnectionDetails(EmbeddedPostgres postgres) {
        String url = postgres.getJdbcUrl("postgres", "postgres");
        return new JdbcConnectionDetails() {
            @Override
            public String getUsername() {
                return "postgres";
            }

            @Override
            public String getPassword() {
                return "postgres"; // not checked: it only listens on this computer
            }

            @Override
            public String getJdbcUrl() {
                return url;
            }
        };
    }

    /** An app that was killed leaves its PostgreSQL running, which would keep the directory locked. */
    private static void stopLeftover(Path data) throws IOException {
        Path pidFile = data.resolve("postmaster.pid");
        if (!Files.exists(pidFile)) {
            return;
        }
        long pid = Long.parseLong(Files.readAllLines(pidFile).getFirst().trim());
        ProcessHandle.of(pid)
                .filter(process -> process.info().command().orElse("").contains("embedded-pg"))
                .ifPresent(process -> {
                    process.destroyForcibly();
                    process.onExit().orTimeout(10, TimeUnit.SECONDS).join();
                });
    }
}
