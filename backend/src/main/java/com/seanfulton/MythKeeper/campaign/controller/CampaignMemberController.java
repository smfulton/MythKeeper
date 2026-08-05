package com.seanfulton.MythKeeper.campaign.controller;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.seanfulton.MythKeeper.campaign.dto.CampaignMemberResponse;
import com.seanfulton.MythKeeper.campaign.service.CampaignMemberService;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import lombok.RequiredArgsConstructor;


@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/members")
@RequiredArgsConstructor
public class CampaignMemberController {

    private final CampaignMemberService campaignMemberService;
    private final UserService userService;

    @GetMapping
    public List<CampaignMemberResponse> getMembers(
            @PathVariable Long campaignId,
            Authentication authentication
    ) {

        User user =
                userService.getUserEntityByUsername(
                        authentication.getName()
                );


        return campaignMemberService.getMembers(
                campaignId,
                user
        );

    }

}