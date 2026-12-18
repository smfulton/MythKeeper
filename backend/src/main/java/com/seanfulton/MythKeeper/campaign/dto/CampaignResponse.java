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

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}