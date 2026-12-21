package com.seanfulton.MythKeeper.campaign.npc.controller;

import java.util.List;

import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.image.ImageFile;
import com.seanfulton.MythKeeper.campaign.image.TokenImage;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.campaign.npc.dto.NpcRequest;
import com.seanfulton.MythKeeper.campaign.npc.dto.NpcResponse;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.npc.service.NpcService;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.common.ratelimit.Limit;
import com.seanfulton.MythKeeper.common.ratelimit.RateLimited;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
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

    @Operation(summary = "The picture itself (send the bearer token; fetch it as a blob)")
    @GetMapping("/{npcId}/image/{imageId}")
    public ResponseEntity<Resource> image(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Npc.class) Long npcId,
            @PathVariable @PublicId(TokenImage.class) Long imageId,
            Authentication authentication
    ) {
        return npcService.image(npcId, imageId, access(campaignId, currentUser(authentication))).toResponse();
    }

    @Operation(summary = "Set the picture: PNG, JPEG or WebP, at most 2 MB and 1024 x 1024 (OWNER/DM)")
    @PutMapping(value = "/{npcId}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RateLimited(Limit.UPLOAD)
    public NpcResponse setImage(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Npc.class) Long npcId,
            @RequestParam("file") MultipartFile file,
            Authentication authentication
    ) {
        return npcService.setImage(npcId, ImageFile.bytes(file), access(campaignId, currentUser(authentication)));
    }

    @Operation(summary = "Take the picture away (OWNER/DM)")
    @DeleteMapping("/{npcId}/image")
    public NpcResponse removeImage(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Npc.class) Long npcId,
            Authentication authentication
    ) {
        return npcService.setImage(npcId, null, access(campaignId, currentUser(authentication)));
    }

    private CampaignAccess access(Long campaignId, User user) {
        return campaignService.getAccess(campaignId, user);
    }

    private User currentUser(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
