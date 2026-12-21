package com.seanfulton.MythKeeper.campaign.advancement.controller;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.seanfulton.MythKeeper.campaign.advancement.dto.AdvancementModeRequest;
import com.seanfulton.MythKeeper.campaign.advancement.dto.AdvancementResponse;
import com.seanfulton.MythKeeper.campaign.advancement.dto.AwardRequest;
import com.seanfulton.MythKeeper.campaign.advancement.entity.AdvancementAward;
import com.seanfulton.MythKeeper.campaign.advancement.service.AdvancementService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

@Tag(name = "Advancement", description = "Experience points, milestone levels and the history of awards. "
        + "Every change answers with all of it as it is now")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/advancement")
@RequiredArgsConstructor
public class AdvancementController {

    private final AdvancementService service;

    private final CampaignService campaignService;

    private final UserService userService;

    @Operation(summary = "XP or milestones, each character's level and XP, and the awards, newest first")
    @GetMapping
    public AdvancementResponse get(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        User user = user(authentication);
        return service.get(access(campaignId, user), user);
    }

    @Operation(summary = "Advance with XP or by milestones (OWNER/DM)")
    @PutMapping("/mode")
    public AdvancementResponse setMode(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody AdvancementModeRequest request,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.setMode(request, access(campaignId, user), user);
    }

    @Operation(summary = "Award XP (each, or split) or levels to some characters (OWNER/DM)")
    @PostMapping("/awards")
    public AdvancementResponse award(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody AwardRequest request,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.award(request, access(campaignId, user), user);
    }

    @Operation(summary = "Take an award back from the characters still there, and forget it (OWNER/DM)")
    @DeleteMapping("/awards/{awardId}")
    public AdvancementResponse takeBack(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(AdvancementAward.class) Long awardId,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.takeBack(awardId, access(campaignId, user), user);
    }

    private CampaignAccess access(Long campaignId, User user) {
        return campaignService.getAccess(campaignId, user);
    }

    private User user(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
