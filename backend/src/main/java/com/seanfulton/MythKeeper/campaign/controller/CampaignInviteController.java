package com.seanfulton.MythKeeper.campaign.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.dto.CampaignInviteResponse;
import com.seanfulton.MythKeeper.campaign.dto.CampaignResponse;
import com.seanfulton.MythKeeper.campaign.dto.CreateInviteRequest;
import com.seanfulton.MythKeeper.campaign.dto.JoinCampaignRequest;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignInvite;
import com.seanfulton.MythKeeper.campaign.service.CampaignInviteService;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.common.ratelimit.Limit;
import com.seanfulton.MythKeeper.common.ratelimit.RateLimited;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Invites", description = "Invite codes: create, list, revoke, join")
@RestController
@RequestMapping("/api/v1/campaigns")
@RequiredArgsConstructor
public class CampaignInviteController {

    private final CampaignInviteService campaignInviteService;

    private final UserService userService;

    @GetMapping("/{campaignId}/invites")
    public List<CampaignInviteResponse> getInvites(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            Authentication authentication
    ) {
        return campaignInviteService.getActiveInvites(campaignId, currentUser(authentication));
    }

    /** Body is optional: with none, the invite is for a PLAYER and lasts 7 days. */
    @PostMapping("/{campaignId}/invites")
    public CampaignInviteResponse createInvite(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody(required = false) CreateInviteRequest request,
            Authentication authentication
    ) {
        return campaignInviteService.createInvite(campaignId, request, currentUser(authentication));
    }

    @DeleteMapping("/{campaignId}/invites/{inviteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeInvite(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignInvite.class) Long inviteId,
            Authentication authentication
    ) {
        campaignInviteService.revokeInvite(campaignId, inviteId, currentUser(authentication));
    }

    @PostMapping("/join")
    @RateLimited(Limit.JOIN)
    public CampaignResponse joinCampaign(
            @Valid @RequestBody JoinCampaignRequest request,
            Authentication authentication
    ) {
        return campaignInviteService.joinCampaign(request, currentUser(authentication));
    }

    private User currentUser(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
