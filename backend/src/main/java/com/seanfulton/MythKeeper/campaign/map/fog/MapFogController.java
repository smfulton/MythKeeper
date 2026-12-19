package com.seanfulton.MythKeeper.campaign.map.fog;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Fog of war", description = "What players may see of a map (OWNER/DM)")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/maps/{mapId}/fog")
@RequiredArgsConstructor
public class MapFogController {

    private final MapFogService fogService;

    private final CampaignService campaignService;

    private final UserService userService;

    @Operation(summary = "Turn the fog on or off; what was revealed is kept (OWNER/DM)")
    @PutMapping
    public MapFog set(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @Valid @RequestBody SetFogRequest request,
            Authentication authentication
    ) {
        return fogService.set(mapId, request, access(campaignId, authentication));
    }

    @Operation(summary = "Reveal or hide one area: a rectangle or a brush stroke (OWNER/DM)")
    @PostMapping("/paint")
    public MapFog paint(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @Valid @RequestBody PaintFogRequest request,
            Authentication authentication
    ) {
        return fogService.paint(mapId, request, access(campaignId, authentication));
    }

    @Operation(summary = "Reveal or hide the whole map (OWNER/DM)")
    @PostMapping("/fill")
    public MapFog fill(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @Valid @RequestBody FillFogRequest request,
            Authentication authentication
    ) {
        return fogService.fill(mapId, request, access(campaignId, authentication));
    }

    private CampaignAccess access(Long campaignId, Authentication authentication) {
        return campaignService.getAccess(campaignId, userService.getUserEntityByUsername(authentication.getName()));
    }
}
