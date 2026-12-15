package com.seanfulton.MythKeeper.campaign.dto;

import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateMemberRoleRequest {

    /** DM or PLAYER. Ownership can't be assigned through this endpoint. */
    @NotNull(message = "Role is required")
    private CampaignRole role;
}
