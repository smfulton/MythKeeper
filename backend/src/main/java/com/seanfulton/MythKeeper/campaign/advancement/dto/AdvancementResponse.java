package com.seanfulton.MythKeeper.campaign.advancement.dto;

import java.time.Instant;
import java.util.List;

import com.seanfulton.MythKeeper.campaign.advancement.entity.AdvancementAward.Kind;
import com.seanfulton.MythKeeper.campaign.entity.Advancement;

/** Where every character stands and what was awarded, newest first. {@code gm}: the reader may award and take back. */
public record AdvancementResponse(
        Advancement mode,
        boolean gm,
        List<Character> characters,
        List<Award> awards
) {

    /** {@code nextLevelAt}: the XP for the next level where the sheet's rules say so (5th Edition), else null. */
    public record Character(String id, String name, String playedBy, boolean mine, int level, long xp, Long nextLevelAt) {}

    public record Award(String id, Kind kind, String reason, String by, Instant at, List<Share> shares) {}

    /** {@code characterId}: null once the character was deleted. */
    public record Share(String characterId, String name, long amount) {}
}
