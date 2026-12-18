package com.seanfulton.MythKeeper.campaign.location.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.location.entity.LocationType;
import com.seanfulton.MythKeeper.campaign.npc.entity.NpcStatus;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class LocationResponse {

    private String id;

    private String campaignId;

    /**
     * The nearest ancestor the caller can see, or null for top level. For players a
     * GM-only parent is skipped, so the tree never points at a hidden location.
     */
    private String parentId;

    private String name;

    private LocationType type;

    private String description;

    /** Always null for players. */
    private String gmNotes;

    private Visibility visibility;

    /** NPCs placed here that the caller can see, alphabetical. */
    private List<NpcSummary> npcs;

    /** True when the requesting user may edit or delete this location (OWNER/DM). */
    private boolean editable;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    public record NpcSummary(String id, String name, NpcStatus status) {}
}
