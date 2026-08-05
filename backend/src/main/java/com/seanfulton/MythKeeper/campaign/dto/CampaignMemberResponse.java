package com.seanfulton.MythKeeper.campaign.dto;

import java.time.LocalDateTime;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class CampaignMemberResponse {

    private String username;

    private String displayName;

    private CampaignRole role;

    private LocalDateTime joinedAt;

}