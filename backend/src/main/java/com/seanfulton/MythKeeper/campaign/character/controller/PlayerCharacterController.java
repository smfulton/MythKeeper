package com.seanfulton.MythKeeper.campaign.character.controller;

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

import com.seanfulton.MythKeeper.campaign.character.dto.CharacterMemberRequest;
import com.seanfulton.MythKeeper.campaign.character.dto.CharacterSettings;
import com.seanfulton.MythKeeper.campaign.character.dto.ClaimStatus;
import com.seanfulton.MythKeeper.campaign.character.dto.CreatePlayerCharacterRequest;
import com.seanfulton.MythKeeper.campaign.character.dto.PlayerCharacterResponse;
import com.seanfulton.MythKeeper.campaign.character.dto.UpdatePlayerCharacterRequest;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.service.PlayerCharacterService;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.PartyMemberResponse;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.PartyService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.image.ImageFile;
import com.seanfulton.MythKeeper.campaign.image.TokenImage;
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

@Tag(name = "Characters", description = "Player characters in a campaign")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/characters")
@RequiredArgsConstructor
public class PlayerCharacterController {

    private final PlayerCharacterService playerCharacterService;

    private final CampaignService campaignService;
    private final PartyService partyService;

    private final UserService userService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlayerCharacterResponse createCharacter(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody CreatePlayerCharacterRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        CampaignAccess access = campaignService.getAccess(campaignId, user);

        return playerCharacterService.createCharacter(request, access.campaign(), user, access.role());
    }

    @GetMapping
    public List<PlayerCharacterResponse> getCharacters(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        CampaignAccess access = campaignService.getAccess(campaignId, user);

        return playerCharacterService.getCharacters(access.campaign(), user, access.role());
    }

    @Operation(summary = "Hit points, defense, conditions and rests of the characters you may change",
            description = "Every character for a GM, a player's own for a player")
    @GetMapping("/party")
    public List<PartyMemberResponse> getParty(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return partyService.party(campaignService.getAccess(campaignId, user), user);
    }

    @GetMapping("/{characterId}")
    public PlayerCharacterResponse getCharacter(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        CampaignAccess access = campaignService.getAccess(campaignId, user);

        return playerCharacterService.getCharacter(characterId, access.campaign(), user, access.role());
    }

    @PutMapping("/{characterId}")
    public PlayerCharacterResponse updateCharacter(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            @Valid @RequestBody UpdatePlayerCharacterRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        CampaignAccess access = campaignService.getAccess(campaignId, user);

        return playerCharacterService.updateCharacter(
                characterId, request, access.campaign(), user, access.role());
    }

    @DeleteMapping("/{characterId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCharacter(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        CampaignAccess access = campaignService.getAccess(campaignId, user);

        playerCharacterService.deleteCharacter(characterId, access.campaign(), user, access.role());
    }

    @Operation(summary = "Claim an unclaimed character (player). 200: it is yours; 202: a GM has to approve it first")
    @PostMapping("/{characterId}/claim")
    public ResponseEntity<PlayerCharacterResponse> claim(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        CampaignAccess access = campaignService.getAccess(campaignId, user);

        PlayerCharacterResponse response =
                playerCharacterService.claim(characterId, access.campaign(), user, access.role());
        return ResponseEntity
                .status(response.getClaimStatus() == ClaimStatus.PENDING ? HttpStatus.ACCEPTED : HttpStatus.OK)
                .body(response);
    }

    @Operation(summary = "Release a character, or withdraw your pending claim (its player, or a GM)")
    @PostMapping("/{characterId}/release")
    public PlayerCharacterResponse release(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        CampaignAccess access = campaignService.getAccess(campaignId, user);

        return playerCharacterService.release(characterId, access.campaign(), user, access.role());
    }

    @Operation(summary = "Assign a character to a member, or to nobody (GM)")
    @PutMapping("/{characterId}/owner")
    public PlayerCharacterResponse assign(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            @RequestBody CharacterMemberRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        CampaignAccess access = campaignService.getAccess(campaignId, user);

        return playerCharacterService.assign(
                characterId, request.username(), access.campaign(), user, access.role());
    }

    @Operation(summary = "Reserve an unclaimed character for one member, or for nobody (GM)")
    @PutMapping("/{characterId}/reservation")
    public PlayerCharacterResponse reserve(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            @RequestBody CharacterMemberRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        CampaignAccess access = campaignService.getAccess(campaignId, user);

        return playerCharacterService.reserve(
                characterId, request.username(), access.campaign(), user, access.role());
    }

    @Operation(summary = "Approve a pending claim (GM)")
    @PostMapping("/{characterId}/claim/approve")
    public PlayerCharacterResponse approveClaim(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        CampaignAccess access = campaignService.getAccess(campaignId, user);

        return playerCharacterService.answerClaim(characterId, true, access.campaign(), user, access.role());
    }

    @Operation(summary = "Decline a pending claim (GM)")
    @PostMapping("/{characterId}/claim/decline")
    public PlayerCharacterResponse declineClaim(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        CampaignAccess access = campaignService.getAccess(campaignId, user);

        return playerCharacterService.answerClaim(characterId, false, access.campaign(), user, access.role());
    }

    @Operation(summary = "The picture itself (send the bearer token; fetch it as a blob)")
    @GetMapping("/{characterId}/image/{imageId}")
    public ResponseEntity<Resource> image(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            @PathVariable @PublicId(TokenImage.class) Long imageId,
            Authentication authentication
    ) {
        return playerCharacterService.image(characterId, imageId, campaignService.getAccess(campaignId, userService.getUserEntityByUsername(authentication.getName())).campaign()).toResponse();
    }

    @Operation(summary = "Set the picture: PNG, JPEG or WebP, at most 2 MB and 1024 x 1024 (its player or OWNER/DM)")
    @PutMapping(value = "/{characterId}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RateLimited(Limit.UPLOAD)
    public PlayerCharacterResponse setImage(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            @RequestParam("file") MultipartFile file,
            Authentication authentication
    ) {
        User user = userService.getUserEntityByUsername(authentication.getName());
        CampaignAccess access = campaignService.getAccess(campaignId, user);
        return playerCharacterService.setImage(characterId, ImageFile.bytes(file), access.campaign(), user, access.role());
    }

    @Operation(summary = "Take the picture away (its player or OWNER/DM)")
    @DeleteMapping("/{characterId}/image")
    public PlayerCharacterResponse removeImage(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            Authentication authentication
    ) {
        User user = userService.getUserEntityByUsername(authentication.getName());
        CampaignAccess access = campaignService.getAccess(campaignId, user);
        return playerCharacterService.setImage(characterId, null, access.campaign(), user, access.role());
    }

    @Operation(summary = "How players get characters in this campaign")
    @GetMapping("/settings")
    public CharacterSettings getSettings(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        return CharacterSettings.of(campaignService.getAccess(campaignId, currentUser(authentication)).campaign());
    }

    @Operation(summary = "Change how players get characters (GM)")
    @PutMapping("/settings")
    public CharacterSettings updateSettings(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody CharacterSettings request,
            Authentication authentication
    ) {
        CampaignAccess access = campaignService.getAccess(campaignId, currentUser(authentication));

        return playerCharacterService.updateSettings(request, access.campaign(), access.role());
    }

    private User currentUser(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
