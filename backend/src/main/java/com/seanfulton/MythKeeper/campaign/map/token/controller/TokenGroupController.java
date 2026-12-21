package com.seanfulton.MythKeeper.campaign.map.token.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MapTokenResponse;
import com.seanfulton.MythKeeper.campaign.map.token.dto.TokenGroupRequest;
import com.seanfulton.MythKeeper.campaign.map.token.dto.UpdateTokenGroupRequest;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenGroup;
import com.seanfulton.MythKeeper.campaign.map.token.service.TokenGroupService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Map tokens")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/maps/{mapId}/token-groups")
@RequiredArgsConstructor
public class TokenGroupController {

    private final TokenGroupService groups;
    private final CampaignService campaignService;
    private final UserService userService;

    @Operation(summary = "Group enemy tokens (OWNER/DM); they leave the groups they were in")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public List<MapTokenResponse> create(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @RequestBody TokenGroupRequest request,
            Authentication authentication
    ) {
        User user = userService.getUserEntityByUsername(authentication.getName());
        return groups.create(mapId, request, campaignService.getAccess(campaignId, user), user);
    }

    @Operation(summary = "Rename a group, or hide or lock every token in it (OWNER/DM)")
    @PatchMapping("/{groupId}")
    public List<MapTokenResponse> update(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @PathVariable @PublicId(TokenGroup.class) Long groupId,
            @RequestBody UpdateTokenGroupRequest request,
            Authentication authentication
    ) {
        User user = userService.getUserEntityByUsername(authentication.getName());
        return groups.update(mapId, groupId, request, campaignService.getAccess(campaignId, user), user);
    }

    @Operation(summary = "Ungroup: the tokens stay (OWNER/DM)")
    @DeleteMapping("/{groupId}")
    public List<MapTokenResponse> ungroup(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @PathVariable @PublicId(TokenGroup.class) Long groupId,
            Authentication authentication
    ) {
        User user = userService.getUserEntityByUsername(authentication.getName());
        return groups.ungroup(mapId, groupId, campaignService.getAccess(campaignId, user), user);
    }
}
