package com.seanfulton.MythKeeper.campaign.handout.dto;

import java.time.Instant;
import java.util.List;

/**
 * @param imageId the picture is at /handouts/{id}/image/{imageId}; null without one
 * @param everyone every member has it, also those who join later
 * @param shownAt when the reader was shown it; for GMs, when anyone first was, or null if nobody has it
 * @param shownTo the chosen players who have it; null for players, who only learn that not everyone does
 * @param createdAt null for players
 */
public record HandoutResponse(
        String id,
        String campaignId,
        String title,
        String body,
        String imageId,
        boolean everyone,
        Instant shownAt,
        List<Reader> shownTo,
        Instant createdAt
) {
    public record Reader(String username, String displayName) {}
}
