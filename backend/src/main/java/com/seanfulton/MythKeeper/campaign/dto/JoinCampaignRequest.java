package com.seanfulton.MythKeeper.campaign.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class JoinCampaignRequest {

    @NotBlank(message = "Invite code is required")
    @Size(max = 32, message = "Invite code must be 32 characters or fewer")
    private String inviteCode;
}