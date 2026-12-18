package com.seanfulton.MythKeeper.campaign.controller;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.dto.CampaignResponse;
import com.seanfulton.MythKeeper.campaign.dto.CreateCampaignRequest;
import com.seanfulton.MythKeeper.campaign.dto.UpdateCampaignRequest;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Campaign CRUD. Invites and joining live in {@link CampaignInviteController}. */
@Tag(name = "Campaigns", description = "Create, list, edit and delete campaigns")
@RestController
@RequestMapping("/api/v1/campaigns")
@RequiredArgsConstructor
public class CampaignController {

    private final CampaignService campaignService;

    private final UserService userService;

    @PostMapping
    public CampaignResponse createCampaign(
            @Valid @RequestBody CreateCampaignRequest request,
            Authentication authentication
    ) {
        return campaignService.createCampaign(request, currentUser(authentication));
    }

    @GetMapping
    public List<CampaignResponse> getMyCampaigns(Authentication authentication) {
        return campaignService.getCampaignsForUser(currentUser(authentication));
    }

    @GetMapping("/{id}")
    public CampaignResponse getCampaign(
            @PathVariable @PublicId(Campaign.class) Long id,
            Authentication authentication
    ) {
        return campaignService.getCampaignForUser(id, currentUser(authentication));
    }

    @PutMapping("/{id}")
    public CampaignResponse updateCampaign(
            @PathVariable @PublicId(Campaign.class) Long id,
            @Valid @RequestBody UpdateCampaignRequest request,
            Authentication authentication
    ) {
        return campaignService.updateCampaign(id, request, currentUser(authentication));
    }

    @DeleteMapping("/{id}")
    public void deleteCampaign(
            @PathVariable @PublicId(Campaign.class) Long id,
            Authentication authentication
    ) {
        campaignService.deleteCampaign(id, currentUser(authentication));
    }

    private User currentUser(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
