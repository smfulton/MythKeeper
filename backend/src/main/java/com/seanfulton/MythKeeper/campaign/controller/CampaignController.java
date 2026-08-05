package com.seanfulton.MythKeeper.campaign.controller;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.seanfulton.MythKeeper.campaign.dto.CampaignResponse;
import com.seanfulton.MythKeeper.campaign.dto.CreateCampaignRequest;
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
            @RequestBody CreateCampaignRequest request,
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

}