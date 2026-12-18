package com.seanfulton.MythKeeper.campaign.npc.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.campaign.npc.dto.NpcRequest;
import com.seanfulton.MythKeeper.campaign.npc.dto.NpcResponse;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.npc.service.NpcService;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "NPCs", description = "Non-player characters")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/npcs")
@RequiredArgsConstructor
public class NpcController {

    private final NpcService npcService;

    private final CampaignService campaignService;

    private final UserService userService;

    @GetMapping
    public List<NpcResponse> getNpcs(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        return npcService.getNpcs(access(campaignId, currentUser(authentication)));
    }

    @GetMapping("/{npcId}")
    public NpcResponse getNpc(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Npc.class) Long npcId,
            Authentication authentication
    ) {
        return npcService.getNpc(npcId, access(campaignId, currentUser(authentication)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public NpcResponse createNpc(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody NpcRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return npcService.createNpc(request, access(campaignId, user), user);
    }

    @PutMapping("/{npcId}")
    public NpcResponse updateNpc(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Npc.class) Long npcId,
            @Valid @RequestBody NpcRequest request,
            Authentication authentication
    ) {
        return npcService.updateNpc(npcId, request, access(campaignId, currentUser(authentication)));
    }

    @DeleteMapping("/{npcId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteNpc(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Npc.class) Long npcId,
            Authentication authentication
    ) {
        npcService.deleteNpc(npcId, access(campaignId, currentUser(authentication)));
    }

    private CampaignAccess access(Long campaignId, User user) {
        return campaignService.getAccess(campaignId, user);
    }

    private User currentUser(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
