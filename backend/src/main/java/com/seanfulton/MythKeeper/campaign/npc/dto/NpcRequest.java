package com.seanfulton.MythKeeper.campaign.npc.dto;

import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.npc.entity.NpcStatus;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

/**
 * Body for creating (POST) or updating (PUT) an NPC.
 * status, creatureSize and visibility are optional: on create they default to ALIVE, MEDIUM and PUBLIC;
 * on update, null keeps the current value. locationId is always applied: null clears it.
 */
@Getter
@Setter
public class NpcRequest {

    @NotBlank(message = "NPC name is required")
    @Size(max = 100, message = "NPC name must be 100 characters or fewer")
    private String name;

    @Size(max = 150, message = "Title must be 150 characters or fewer")
    private String title;

    private NpcStatus status;

    private CreatureSize creatureSize;

    /** A location in the same campaign, or null for none. */
    @PublicId(Location.class)
    private Long locationId;

    @Size(max = 20000, message = "Description must be 20,000 characters or fewer")
    private String description;

    @Size(max = 20000, message = "GM notes must be 20,000 characters or fewer")
    private String gmNotes;

    private Visibility visibility;
}
