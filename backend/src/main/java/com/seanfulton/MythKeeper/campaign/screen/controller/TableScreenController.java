package com.seanfulton.MythKeeper.campaign.screen.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.screen.dto.ScreenHandoutRequest;
import com.seanfulton.MythKeeper.campaign.screen.dto.ScreenInviteRequest;
import com.seanfulton.MythKeeper.campaign.screen.dto.TableScreenResponse;
import com.seanfulton.MythKeeper.campaign.screen.dto.TableScreenSettingsRequest;
import com.seanfulton.MythKeeper.campaign.screen.service.TableScreenService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

@Tag(name = "Table screen", description = "The GMs' switches for the live table on a TV or projector (OWNER/DM)")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/screen")
@RequiredArgsConstructor
public class TableScreenController {

    private final TableScreenService screenService;

    private final CampaignService campaignService;

    private final UserService userService;

    @Operation(summary = "The table screen's link and what it shows; code is null while it is off")
    @GetMapping
    public TableScreenResponse get(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        return screenService.get(access(campaignId, authentication));
    }

    @Operation(summary = "Switch it on, or give it a new link; the old one stops working at once")
    @PostMapping
    public TableScreenResponse newLink(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        return screenService.newLink(access(campaignId, authentication));
    }

    @Operation(summary = "Switch it off; its link stops working at once")
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void switchOff(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        screenService.switchOff(access(campaignId, authentication));
    }

    @Operation(summary = "Change what it shows; what is left out stays as it is")
    @PutMapping("/settings")
    public TableScreenResponse change(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @RequestBody TableScreenSettingsRequest request,
            Authentication authentication
    ) {
        return screenService.change(request, access(campaignId, authentication));
    }

    @Operation(summary = "Show a handout over the map, or put it away with handoutId null")
    @PutMapping("/handout")
    public TableScreenResponse showHandout(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @RequestBody ScreenHandoutRequest request,
            Authentication authentication
    ) {
        return screenService.showHandout(request.handoutId(), access(campaignId, authentication));
    }

    @Operation(summary = "Show the QR code of an invite over everything, or put it away; the invite is for a player and lasts at most a day")
    @PutMapping("/invite")
    public TableScreenResponse showInvite(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @RequestBody ScreenInviteRequest request,
            Authentication authentication
    ) {
        return screenService.showInvite(request.shown(), access(campaignId, authentication),
                userService.getUserEntityByUsername(authentication.getName()));
    }

    private CampaignAccess access(Long campaignId, Authentication authentication) {
        return campaignService.getAccess(campaignId, userService.getUserEntityByUsername(authentication.getName()));
    }
}
