package com.seanfulton.MythKeeper.campaign.controller;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.dto.InvitationResponse;
import com.seanfulton.MythKeeper.campaign.dto.JoinCampaignRequest;
import com.seanfulton.MythKeeper.campaign.service.CampaignInviteService;
import com.seanfulton.MythKeeper.common.ratelimit.Limit;
import com.seanfulton.MythKeeper.common.ratelimit.RateLimited;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Open to everyone: an invite link is opened before signing up. */
@Tag(name = "Invites")
@RestController
@RequestMapping("/api/v1/invitations")
@RequiredArgsConstructor
public class InvitationController {

    private final CampaignInviteService inviteService;

    private final UserService userService;

    /** A POST, so that the code isn't in an address, which logs keep. */
    @Operation(summary = "What an invite code is for: the campaign's name and who invites. Needs no sign-in")
    @PostMapping
    @RateLimited(Limit.INVITATION)
    public InvitationResponse look(@Valid @RequestBody JoinCampaignRequest request, Authentication authentication) {
        return inviteService.look(request.getInviteCode(),
                authentication == null ? null : userService.getUserEntityByUsername(authentication.getName()));
    }
}
