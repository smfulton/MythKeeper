package com.seanfulton.MythKeeper.campaign.backup;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.seanfulton.MythKeeper.campaign.entity.Advancement;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.location.entity.LocationType;
import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.campaign.npc.entity.NpcStatus;
import com.seanfulton.MythKeeper.campaign.quest.entity.QuestStatus;
import com.seanfulton.MythKeeper.campaign.safety.entity.SafetyKind;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * A campaign as a file: what a GM prepared and wrote, to keep or to start again from. {@code key}s tie things
 * together inside the file (an NPC's place, a quest's giver); they are the ids the campaign had, and mean
 * nothing anywhere else. Not in it: members, uploads (maps, pictures), loot holdings, the schedule, journals.
 *
 * <p>Version 1. Import refuses other formats and newer versions; fields it doesn't know are ignored.
 */
public record CampaignBackup(
        @NotNull(message = "This isn't a MythKeeper campaign file")
        @Pattern(regexp = FORMAT, message = "This isn't a MythKeeper campaign file") String format,
        @NotNull(message = "This isn't a MythKeeper campaign file")
        @Min(value = 1, message = "Unknown file version")
        @Max(value = VERSION, message = "This file is from a newer MythKeeper") Integer version,
        Instant exportedAt,
        @NotNull(message = "The file has no campaign") @Valid Settings campaign,
        @Size(max = 2000, message = "Too many locations") List<@NotNull @Valid Place> locations,
        @Size(max = 2000, message = "Too many NPCs") List<@NotNull @Valid Person> npcs,
        @Size(max = 2000, message = "Too many quests") List<@NotNull @Valid Task> quests,
        @Size(max = 1000, message = "Too many sessions") List<@NotNull @Valid Session> sessions,
        @Size(max = 500, message = "Too many characters") List<@NotNull @Valid Hero> characters,
        @Size(max = 200, message = "Too many lines and veils") List<@NotNull @Valid Topic> safety,
        @Size(max = 10, message = "Too many currencies") List<@NotNull @Size(min = 1, max = 30) String> currencies,
        @Valid Agreement sessionZero
) {

    public static final String FORMAT = "mythkeeper-campaign";

    public static final int VERSION = 1;

    public record Settings(
            @NotBlank(message = "The campaign has no name") @Size(max = 255) String name,
            String description,
            @Size(max = 100) String system,
            @Min(1) @Max(20) Integer maxCharactersPerPlayer,
            Boolean playersCreateCharacters,
            Boolean claimsNeedApproval,
            Boolean initiativeEnabled,
            Advancement advancement
    ) {}

    public record Place(
            @NotBlank @Size(max = 40) String key,
            @Size(max = 40) String parentKey,
            @NotBlank @Size(max = 100) String name,
            LocationType type,
            @Size(max = 20000) String description,
            @Size(max = 20000) String gmNotes,
            Visibility visibility
    ) {}

    public record Person(
            @NotBlank @Size(max = 40) String key,
            @NotBlank @Size(max = 100) String name,
            @Size(max = 150) String title,
            NpcStatus status,
            CreatureSize creatureSize,
            @Size(max = 40) String locationKey,
            @Size(max = 20000) String description,
            @Size(max = 20000) String gmNotes,
            Visibility visibility
    ) {}

    public record Task(
            @NotBlank @Size(max = 150) String title,
            QuestStatus status,
            @Size(max = 255) String reward,
            @Size(max = 20000) String description,
            @Size(max = 20000) String gmNotes,
            Visibility visibility,
            @Size(max = 40) String giverKey,
            @Size(max = 40) String locationKey
    ) {}

    public record Session(
            @NotNull @Min(1) @Max(100_000) Integer number,
            @NotBlank @Size(max = 150) String title,
            LocalDate playedOn,
            @Size(max = 50_000) String summary,
            @Size(max = 50_000) String gmNotes,
            Visibility visibility
    ) {}

    /** {@code template}: the sheet's template key, as "fifth-edition"; {@code sheet}: what was filled in on it. */
    public record Hero(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 100) String race,
            @Size(max = 100) String className,
            @Min(1) @Max(30) Integer level,
            @Min(0) @Max(1_000_000_000_000L) Long xp,
            CreatureSize creatureSize,
            @Size(max = 20000) String description,
            @Size(max = 40) String template,
            Map<String, Object> sheet
    ) {}

    /** Session zero, without anyone's answers. Missing in files from before it. */
    public record Agreement(@Size(max = 20000) String tone, @Size(max = 20000) String houseRules, @Size(max = 20000) String expectations) {}

    public record Topic(@NotNull SafetyKind kind, @NotBlank @Size(max = 200) String text) {}
}
