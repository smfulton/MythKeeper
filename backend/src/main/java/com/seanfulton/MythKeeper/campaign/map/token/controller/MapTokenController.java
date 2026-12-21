package com.seanfulton.MythKeeper.campaign.map.token.controller;

import java.util.List;

import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.token.dto.AddTokensRequest;
import com.seanfulton.MythKeeper.campaign.map.token.dto.BulkTokenRequest;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MapTokenResponse;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MoveTokensRequest;
import com.seanfulton.MythKeeper.campaign.map.token.dto.RestoreTokenRequest;
import com.seanfulton.MythKeeper.campaign.map.token.dto.UpdateTokenRequest;
import com.seanfulton.MythKeeper.campaign.map.token.entity.MapToken;
import com.seanfulton.MythKeeper.campaign.map.token.service.MapTokenService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.common.ratelimit.Limit;
import com.seanfulton.MythKeeper.common.ratelimit.RateLimited;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Map tokens", description = "Tokens on a map: the GM places and manages them; players see and move their own on the map shown live")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/maps/{mapId}/tokens")
@RequiredArgsConstructor
public class MapTokenController {

    private final MapTokenService tokenService;

    private final CampaignService campaignService;

    private final UserService userService;

    @Operation(summary = "A map's tokens (OWNER/DM: all, with HP; players: the shown map's visible tokens)")
    @GetMapping
    public List<MapTokenResponse> list(@PathVariable @PublicId(Campaign.class) Long campaignId, @PathVariable @PublicId(CampaignMap.class) Long mapId, Authentication authentication) {
        User user = currentUser(authentication);
        return tokenService.list(mapId, access(campaignId, user), user);
    }

    @Operation(summary = "Place a character, an NPC, or enemies (count 1..50, grouped) (OWNER/DM)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public List<MapTokenResponse> add(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @Valid @RequestBody AddTokensRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return tokenService.add(mapId, request, access(campaignId, user), user);
    }

    @Operation(summary = "Move tokens (OWNER/DM: any unlocked token; players: their own character's)")
    @PutMapping("/positions")
    public List<MapTokenResponse> move(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @Valid @RequestBody MoveTokensRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return tokenService.move(mapId, request, access(campaignId, user), user);
    }

    @Operation(summary = "Change a token: name, hidden, locked, size, rotation, HP, conditions (players: their own token's conditions)")
    @PatchMapping("/{tokenId}")
    public MapTokenResponse update(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @PathVariable @PublicId(MapToken.class) Long tokenId,
            @RequestBody UpdateTokenRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return tokenService.update(mapId, tokenId, request, access(campaignId, user), user);
    }

    @Operation(summary = "Remove a token (OWNER/DM)")
    @DeleteMapping("/{tokenId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable @PublicId(Campaign.class) Long campaignId, @PathVariable @PublicId(CampaignMap.class) Long mapId, @PathVariable @PublicId(MapToken.class) Long tokenId, Authentication authentication) {
        tokenService.remove(mapId, tokenId, access(campaignId, currentUser(authentication)));
    }

    @Operation(summary = "Remove every token and restart the numbers (OWNER/DM)")
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@PathVariable @PublicId(Campaign.class) Long campaignId, @PathVariable @PublicId(CampaignMap.class) Long mapId, Authentication authentication) {
        tokenService.clear(mapId, access(campaignId, currentUser(authentication)));
    }

    @Operation(summary = "Put a removed token back with its old number (OWNER/DM; the undo)")
    @PostMapping("/restore")
    @ResponseStatus(HttpStatus.CREATED)
    public MapTokenResponse restore(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @Valid @RequestBody RestoreTokenRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return tokenService.restore(mapId, request, access(campaignId, user), user);
    }

    @Operation(summary = "Damage, heal or change the conditions of many tokens at once (OWNER/DM); returns those that changed")
    @PostMapping("/bulk")
    public List<MapTokenResponse> bulk(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @RequestBody BulkTokenRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return tokenService.bulk(mapId, request, access(campaignId, user), user);
    }

    @Operation(summary = "A token's picture (send the bearer token; fetch it as a blob)")
    @GetMapping("/{tokenId}/image/{imageId}")
    public ResponseEntity<Resource> image(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @PathVariable @PublicId(MapToken.class) Long tokenId,
            @PathVariable @PublicId(TokenImage.class) Long imageId,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return tokenService.image(mapId, tokenId, imageId, access(campaignId, user), user).toResponse();
    }

    @Operation(summary = "Give enemies one picture together: PNG, JPEG or WebP, at most 2 MB and 1024 x 1024 (OWNER/DM)")
    @PutMapping(value = "/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RateLimited(Limit.UPLOAD)
    public List<MapTokenResponse> setImage(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @RequestParam("file") MultipartFile file,
            @RequestParam List<String> tokenIds,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return tokenService.setImage(mapId, tokenIds, ImageFile.bytes(file), access(campaignId, user), user);
    }

    @Operation(summary = "Take the picture of enemies away (OWNER/DM)")
    @DeleteMapping("/image")
    public List<MapTokenResponse> removeImage(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @RequestParam List<String> tokenIds,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return tokenService.setImage(mapId, tokenIds, null, access(campaignId, user), user);
    }

    private CampaignAccess access(Long campaignId, User user) {
        return campaignService.getAccess(campaignId, user);
    }

    private User currentUser(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
