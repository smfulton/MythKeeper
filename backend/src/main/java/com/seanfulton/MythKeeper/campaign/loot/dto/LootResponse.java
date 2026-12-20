package com.seanfulton.MythKeeper.campaign.loot.dto;

import java.time.Instant;
import java.util.List;

/** The whole loot as the reader may see it: for players, {@code treasures} is empty and {@code gmNotes} null, also if there are any. */
public record LootResponse(
        List<Currency> currencies,
        Contents stash,
        List<Carrier> characters,
        List<Treasure> treasures,
        /** Newest first. */
        List<LogLine> log
) {

    public record Currency(String id, String name) {}

    public record Contents(List<Money> money, List<Item> items) {}

    /** Only what there is some of. */
    public record Money(String currencyId, long amount) {}

    public record Item(String id, String name, long quantity, String notes, String gmNotes) {}

    /** {@code editable}: whether the reader may take from and give away what this character carries. */
    public record Carrier(
            String id, String name, String playedBy, boolean mine, boolean editable, List<Money> money, List<Item> items) {}

    public record Treasure(String id, String name, List<Money> money, List<Item> items) {}

    public record LogLine(String text, Instant at) {}
}
