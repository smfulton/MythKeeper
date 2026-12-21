package com.seanfulton.MythKeeper.monitoring.dto;

import java.time.Instant;

/** How the server is doing. A size or time that isn't known is null. */
public record ServerStatusResponse(
        Instant startedAt,
        Database database,
        Storage storage,
        int errorsLastDay
) {

    public record Database(String version, String migration, long sizeBytes, long answeredInMillis) {}

    /** {@code problem}: why a test file could not be written, read and deleted; null when it could. */
    public record Storage(String problem, Long freeBytes, Long totalBytes) {}

    /** {@code problem}: what the mail server said; null when it answered, or email is off. */
    public record Email(boolean on, String problem) {}
}
