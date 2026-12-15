package com.seanfulton.MythKeeper.campaign.dto;

import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

/** Optional body for creating an invite. Omitted fields fall back to PLAYER / 7 days. */
@Getter
@Setter
public class CreateInviteRequest {

    /** PLAYER or DM. Only the campaign owner may issue DM invites. */
    private CampaignRole role;

    @Min(value = 1, message = "Invite must last at least 1 day")
    @Max(value = 30, message = "Invite can last at most 30 days")
    private Integer expiresInDays;
}
