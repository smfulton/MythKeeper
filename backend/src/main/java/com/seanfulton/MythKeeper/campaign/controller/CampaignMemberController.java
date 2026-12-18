package com.seanfulton.MythKeeper.campaign.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.dto.CampaignMemberResponse;
import com.seanfulton.MythKeeper.campaign.dto.UpdateMemberRoleRequest;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.service.CampaignMemberService;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Members", description = "Campaign members: list, change role, remove, leave")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/members")
@RequiredArgsConstructor
public class CampaignMemberController {

    private final CampaignMemberService campaignMemberService;

    private final UserService userService;

    @GetMapping
    public List<CampaignMemberResponse> getMembers(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            Authentication authentication
    ) {
        return campaignMemberService.getMembers(campaignId, currentUser(authentication));
    }

    @PatchMapping("/{username}")
    public CampaignMemberResponse updateRole(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable String username,
            @Valid @RequestBody UpdateMemberRoleRequest request,
            Authentication authentication
    ) {
        return campaignMemberService.updateRole(
                campaignId, username, request.getRole(), currentUser(authentication));
    }

    /** Remove a member, or pass your own username to leave the campaign. */
    @DeleteMapping("/{username}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable String username,
            Authentication authentication
    ) {
        campaignMemberService.removeMember(campaignId, username, currentUser(authentication));
    }

    private User currentUser(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
