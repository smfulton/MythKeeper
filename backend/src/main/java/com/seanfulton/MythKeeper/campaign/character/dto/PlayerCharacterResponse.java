package com.seanfulton.MythKeeper.campaign.character.dto;

import java.time.LocalDateTime;

import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class PlayerCharacterResponse {

    private String id;

    private String campaignId;

    private String campaignName;

    private String name;

    private String race;

    private String className;

    private Integer level;

    /** Experience points; only awards change them. */
    private long xp;

    private CreatureSize creatureSize;

    /** The picture's id, for its address; null when there is none. */
    private String imageId;

    private String description;

    /** The character in one line, worded by its sheet's template. May be null. */
    private String summary;

    private ClaimStatus claimStatus;

    /** Null while unclaimed. */
    private String ownerUsername;

    private String ownerDisplayName;

    private LocalDateTime claimedAt;

    /** While unclaimed: the only member who may claim it, if any. */
    private String reservedForUsername;

    private String reservedForDisplayName;

    /** While PENDING: whose claim waits for a GM. */
    private String requestedByUsername;

    private String requestedByDisplayName;

    /** True when the requesting user may edit this character. */
    private boolean editable;

    /** True when the requesting player can claim it right now. */
    private boolean claimable;

    /** True when the requesting user may release it, or withdraw their own pending claim. */
    private boolean canRelease;

    private boolean canDelete;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
