package com.seanfulton.MythKeeper.campaign.journal.dto;

import java.time.Instant;

/**
 * {@code mine}: the reader wrote it, and may change and delete it. {@code session}: null when there is none,
 * or when the reader may not see it.
 */
public record JournalEntryResponse(
        String id,
        String title,
        String body,
        boolean shared,
        String author,
        boolean mine,
        Session session,
        Instant createdAt,
        Instant updatedAt
) {

    public record Session(String id, int number, String title) {}
}
