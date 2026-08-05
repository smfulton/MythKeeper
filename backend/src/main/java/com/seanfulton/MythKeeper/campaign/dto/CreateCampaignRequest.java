package com.seanfulton.MythKeeper.campaign.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateCampaignRequest {

    private String name;

    private String description;

    private String system;
}