package com.seanfulton.MythKeeper.campaign.sessionzero;

import java.time.Instant;
import java.util.List;

import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class SessionZeroDtos {

    public static final int MAX_TEXT = 20_000;

    private SessionZeroDtos() {}

    /**
     * {@code version}: the one the writer saw, 0 before anything was written. {@code askAgain}: whether the table
     * must accept the change (default true); false for a typo.
     */
    public record SessionZeroRequest(
            @Size(max = MAX_TEXT, message = "Tone must be 20,000 characters or fewer") String tone,
            @Size(max = MAX_TEXT, message = "House rules must be 20,000 characters or fewer") String houseRules,
            @Size(max = MAX_TEXT, message = "Expectations must be 20,000 characters or fewer") String expectations,
            @NotNull(message = "Version is required") @Min(0) Integer version,
            Boolean askAgain
    ) {}

    public record AcceptRequest(@NotNull(message = "Version is required") Integer version) {}

    /**
     * {@code version} is 0 while nothing is written. {@code members}: everyone's answer, for GMs only (null for players).
     */
    public record SessionZeroResponse(
            String tone,
            String houseRules,
            String expectations,
            int version,
            Instant updatedAt,
            String updatedBy,
            Integer myAcceptedVersion,
            Instant myAcceptedAt,
            List<MemberAnswer> members
    ) {}

    /** {@code acceptedVersion} null: never accepted; lower than the version: accepted an older one. */
    public record MemberAnswer(String username, String displayName, CampaignRole role, Integer acceptedVersion, Instant acceptedAt) {}
}
