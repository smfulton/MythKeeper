package com.seanfulton.MythKeeper.campaign.live.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * One page of the chat, rolls and notes played under a session log entry, oldest first, holding
 * only what the reader may read. An entry can have been played live several times.
 */
public record SessionChatResponse(
        List<LiveSessionPart> liveSessions,
        List<LiveMessageResponse> messages,
        /** There are older messages: ask again with {@code before} set to the first message's id. */
        boolean hasMore
) {

    /** One sitting; endedAt is null while it's running. */
    public record LiveSessionPart(String id, String startedByName, LocalDateTime startedAt, LocalDateTime endedAt) {}
}
