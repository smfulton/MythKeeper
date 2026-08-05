package com.seanfulton.MythKeeper.campaign.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class CampaignResponse {

    private Long id;

    private String name;

    private String description;

    private String system;

    private LocalDateTime createdAt;
}