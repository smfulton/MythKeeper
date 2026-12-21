package com.seanfulton.MythKeeper.campaign.recent;

import java.time.Instant;
import java.util.List;

/**
 * What changed since {@code since}, newest first. {@code lastSession}: the session log entry of the live
 * session that ended then; null when it was a chosen time or no live session has ended yet (then the last 14 days).
 */
public record RecentChangesResponse(Instant since, LastSession lastSession, List<RecentChange> changes, boolean more) {

    public record LastSession(String id, Integer number, String title) {}
}
