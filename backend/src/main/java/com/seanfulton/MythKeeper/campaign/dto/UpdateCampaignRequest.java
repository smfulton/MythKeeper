package com.seanfulton.MythKeeper.campaign.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateCampaignRequest {

    @NotBlank(message = "Campaign name is required")
    @Size(max = 255, message = "Campaign name must be 255 characters or fewer")
    private String name;

    private String description;

    @Size(max = 100, message = "System must be 100 characters or fewer")
    private String system;

    /** Null keeps the current choice. */
    private Boolean initiativeEnabled;
}