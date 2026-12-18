package com.seanfulton.MythKeeper.campaign.map.dto;

import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Rename a map and set (or clear, with null) the location it shows. */
public record UpdateCampaignMapRequest(

        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must be 100 characters or fewer")
        String name,

        @PublicId(Location.class) Long locationId

) {}
