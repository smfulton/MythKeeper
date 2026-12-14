package com.seanfulton.MythKeeper.campaign.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.seanfulton.MythKeeper.campaign.dto.CampaignInviteResponse;
import com.seanfulton.MythKeeper.campaign.dto.CampaignResponse;
import com.seanfulton.MythKeeper.campaign.dto.CreateCampaignRequest;
import com.seanfulton.MythKeeper.campaign.dto.JoinCampaignRequest;
import com.seanfulton.MythKeeper.campaign.dto.UpdateCampaignRequest;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import lombok.RequiredArgsConstructor;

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

        User user =
                userService.getUserEntityByUsername(
                        authentication.getName()
                );

        return campaignService.createCampaign(
                request,
                user
        );
    }

    @GetMapping
    public List<CampaignResponse> getMyCampaigns(
            Authentication authentication
    ) {

        User user =
                userService.getUserEntityByUsername(
                        authentication.getName()
                );

        return campaignService.getCampaignsForUser(
                user
        );
    }

    @GetMapping("/{id}")
    public CampaignResponse getCampaign(
            @PathVariable Long id,
            Authentication authentication
    ) {

        User user =
                userService.getUserEntityByUsername(
                        authentication.getName()
                );

        return campaignService.getCampaignForUser(
                id,
                user
        );
    }

    @PutMapping("/{id}")
    public CampaignResponse updateCampaign(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCampaignRequest request,
            Authentication authentication
    ) {

        User user =
                userService.getUserEntityByUsername(
                        authentication.getName()
                );

        return campaignService.updateCampaign(
                id,
                request,
                user
        );
    }

    @DeleteMapping("/{id}")
    public void deleteCampaign(
            @PathVariable Long id,
            Authentication authentication
    ) {

        User user =
                userService.getUserEntityByUsername(
                        authentication.getName()
                );

        campaignService.deleteCampaign(
                id,
                user
        );
    }

    @PostMapping("/{id}/invites")
    public CampaignInviteResponse createInvite(
            @PathVariable Long id,
            Authentication authentication
    ) {

        User user =
                userService.getUserEntityByUsername(
                        authentication.getName()
                );

        return campaignService.createInvite(
                id,
                user
        );
    }

    @PostMapping("/join")
    public CampaignResponse joinCampaign(
            @Valid @RequestBody JoinCampaignRequest request,
            Authentication authentication
    ) {

        User user =
                userService.getUserEntityByUsername(
                        authentication.getName()
                );

        return campaignService.joinCampaign(
                request,
                user
        );
    }
}