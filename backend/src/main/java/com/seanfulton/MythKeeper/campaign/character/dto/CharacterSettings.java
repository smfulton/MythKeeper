package com.seanfulton.MythKeeper.campaign.character.dto;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** How players get characters in a campaign. Read by every member, changed by GMs. */
public record CharacterSettings(

        @NotNull(message = "Characters per player is required")
        @Min(value = 1, message = "Characters per player must be at least 1")
        @Max(value = 20, message = "Characters per player must be 20 or lower")
        Integer maxPerPlayer,

        @NotNull(message = "claimsLocked is required")
        Boolean claimsLocked,

        @NotNull(message = "claimsNeedApproval is required")
        Boolean claimsNeedApproval,

        @NotNull(message = "playersCreate is required")
        Boolean playersCreate
) {

    public static CharacterSettings of(Campaign campaign) {
        return new CharacterSettings(campaign.getMaxCharactersPerPlayer(), campaign.isClaimsLocked(),
                campaign.isClaimsNeedApproval(), campaign.isPlayersCreateCharacters());
    }
}
