package com.seanfulton.MythKeeper.campaign.dto;

import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class CampaignResponse {

    private String id;

    private String name;

    private String description;

    private String system;

    private String ownerUsername;

    private CampaignRole role;

    /** False hides the initiative tracker at the live table. */
    private boolean initiativeEnabled;

    /** Anything but ACTIVE: read-only. */
    private com.seanfulton.MythKeeper.campaign.entity.CampaignStatus status;

    private java.time.Instant statusChangedAt;

    /** The ready-made one to look around in. */
    private boolean sample;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}