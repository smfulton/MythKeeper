package com.seanfulton.MythKeeper.campaign.quest.dto;

import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.quest.entity.QuestStatus;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

/**
 * Body for creating (POST) or updating (PUT) a quest.
 * status and visibility are optional: on create they default to ACTIVE and PUBLIC;
 * on update, null keeps the current value. giverNpcId and locationId are always
 * applied: null clears them.
 */
@Getter
@Setter
public class QuestRequest {

    @NotBlank(message = "Quest title is required")
    @Size(max = 150, message = "Quest title must be 150 characters or fewer")
    private String title;

    private QuestStatus status;

    @Size(max = 255, message = "Reward must be 255 characters or fewer")
    private String reward;

    /** An NPC in the same campaign, or null for none. */
    @PublicId(Npc.class)
    private Long giverNpcId;

    /** A location in the same campaign, or null for none. */
    @PublicId(Location.class)
    private Long locationId;

    @Size(max = 20000, message = "Description must be 20,000 characters or fewer")
    private String description;

    @Size(max = 20000, message = "GM notes must be 20,000 characters or fewer")
    private String gmNotes;

    private Visibility visibility;
}
