package com.seanfulton.MythKeeper.user.dto;

import java.time.Instant;
import java.util.List;

import com.seanfulton.MythKeeper.campaign.schedule.entity.Attendance;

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

    /** The next planned sessions (at most 5) in the user's campaigns, soonest first. */
    private List<NextSession> nextSessions;

    /** Polls with a date still to come that the user hasn't answered. */
    private List<PollToAnswer> pollsToAnswer;

    /** The answer is the user's own, null until they give one. */
    public record NextSession(
            String id, String campaignId, String campaignName, String title, Instant startsAt, int durationMinutes, Attendance answer) {}

    public record PollToAnswer(String id, String campaignId, String campaignName, String title) {}

    public record CharacterPick(String campaignId, String campaignName) {}
}
