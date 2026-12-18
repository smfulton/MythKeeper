package com.seanfulton.MythKeeper.campaign.location.dto;

import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.location.entity.LocationType;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

/**
 * Body for creating (POST) or updating (PUT) a location.
 * parentId is always applied: null means top level. type and visibility are optional:
 * on create they default to OTHER and PUBLIC; on update, null keeps the current value.
 */
@Getter
@Setter
public class LocationRequest {

    @NotBlank(message = "Location name is required")
    @Size(max = 100, message = "Location name must be 100 characters or fewer")
    private String name;

    @PublicId(Location.class)
    private Long parentId;

    private LocationType type;

    @Size(max = 20000, message = "Description must be 20,000 characters or fewer")
    private String description;

    @Size(max = 20000, message = "GM notes must be 20,000 characters or fewer")
    private String gmNotes;

    private Visibility visibility;
}
