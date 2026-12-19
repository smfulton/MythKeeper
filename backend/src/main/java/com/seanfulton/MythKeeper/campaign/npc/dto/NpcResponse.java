package com.seanfulton.MythKeeper.campaign.npc.dto;

import java.time.LocalDateTime;

import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.npc.entity.NpcStatus;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class NpcResponse {

    private String id;

    private String campaignId;

    private String name;

    private String title;

    private NpcStatus status;

    private CreatureSize creatureSize;

    /** The picture's id, for its address; null when there is none. */
    private String imageId;

    /** Null when unset, or when the location is GM-only and the caller is a player. */
    private String locationId;

    private String locationName;

    private String description;

    /** Always null for players. */
    private String gmNotes;

    private Visibility visibility;

    /** Null if the author's account was deleted. */
    private String createdByUsername;

    /** True when the requesting user may edit or delete this NPC (OWNER/DM). */
    private boolean editable;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
