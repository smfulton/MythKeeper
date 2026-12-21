package com.seanfulton.MythKeeper.campaign.recent;

import java.time.Instant;

/**
 * One thing that changed. {@code id}: the item's public id where it can be opened (session, quest, NPC,
 * location, handout, journal entry), else null. {@code isNew}: made since, not only changed.
 */
public record RecentChange(Kind kind, String id, String title, String detail, boolean isNew, Instant at) {

    public enum Kind { SESSION, QUEST, NPC, LOCATION, HANDOUT, LOOT, AWARD, JOURNAL }
}
