package com.seanfulton.MythKeeper.campaign.sample;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.dto.CampaignResponse;
import com.seanfulton.MythKeeper.common.ratelimit.Limit;
import com.seanfulton.MythKeeper.common.ratelimit.RateLimited;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Sample campaign")
@RestController
@RequestMapping("/api/v1/campaigns/sample")
@RequiredArgsConstructor
public class SampleCampaignController {

    private final SampleCampaignService service;

    private final UserService userService;

    @Operation(summary = "My sample campaign, with maps, characters and a story; made now if I have none")
    @PostMapping
    @RateLimited(Limit.HEAVY)
    public CampaignResponse open(Authentication authentication) {
        return service.open(userService.getUserEntityByUsername(authentication.getName()));
    }
}
