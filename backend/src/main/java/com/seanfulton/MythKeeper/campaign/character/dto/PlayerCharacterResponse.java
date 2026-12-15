package com.seanfulton.MythKeeper.campaign.character.dto;

import java.time.LocalDateTime;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class PlayerCharacterResponse {

    private Long id;

    private Long campaignId;

    private String campaignName;

    private String name;

    private String race;

    private String className;

    private Integer level;

    private String description;

    private String ownerUsername;

    private String ownerDisplayName;

    /** True when the requesting user may edit or delete this character. */
    private boolean editable;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
