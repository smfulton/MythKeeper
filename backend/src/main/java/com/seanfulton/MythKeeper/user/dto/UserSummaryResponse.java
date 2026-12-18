package com.seanfulton.MythKeeper.user.dto;

import java.util.List;

import lombok.Builder;
import lombok.Getter;

/** Counts for the signed-in user's dashboard. Each count respects campaign visibility rules. */
@Getter
@Builder
public class UserSummaryResponse {

    /** Campaigns the user belongs to, in any role. */
    private long campaigns;

    /** The user's own characters, in campaigns they still belong to. */
    private long characters;

    /** Sessions the user can see: all of them where they are OWNER/DM, otherwise PUBLIC only. */
    private long sessions;

    /** ACTIVE quests the user can see, by the same rule as sessions. */
    private long activeQuests;

    /** Campaigns where the user has no character yet and could claim one. */
    private List<CharacterPick> charactersToPick;

    public record CharacterPick(String campaignId, String campaignName) {}
}
