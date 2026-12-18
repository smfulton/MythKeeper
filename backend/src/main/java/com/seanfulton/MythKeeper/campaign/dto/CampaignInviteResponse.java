package com.seanfulton.MythKeeper.campaign.dto;

import java.time.LocalDateTime;

import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class CampaignInviteResponse {

    private String id;

    private String inviteCode;

    private CampaignRole role;

    private LocalDateTime expiresAt;

    private LocalDateTime createdAt;
}
