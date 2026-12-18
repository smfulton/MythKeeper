package com.seanfulton.MythKeeper.campaign.quest.dto;

import java.time.LocalDateTime;

import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.quest.entity.QuestStatus;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class QuestResponse {

    private String id;

    private String campaignId;

    private String title;

    private QuestStatus status;

    private String reward;

    /** Null when unset, or when the NPC is GM-only and the caller is a player. */
    private String giverNpcId;

    private String giverName;

    /** Null when unset, or when the location is GM-only and the caller is a player. */
    private String locationId;

    private String locationName;

    private String description;

    /** Always null for players. */
    private String gmNotes;

    private Visibility visibility;

    /** True when the requesting user may edit or delete this quest (OWNER/DM). */
    private boolean editable;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
