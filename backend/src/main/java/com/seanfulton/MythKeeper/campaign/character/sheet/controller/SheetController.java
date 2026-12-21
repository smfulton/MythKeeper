package com.seanfulton.MythKeeper.campaign.character.sheet.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.ChangeTemplateRequest;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.SheetResponse;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.SheetPlayRequest;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.SheetRestRequest;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.SheetRestResponse;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.SheetRollRequest;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.SheetRollResponse;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.UpdateSheetRequest;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetPlayService;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetRollService;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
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

@Tag(name = "Character sheets", description = "A character's values in its sheet template")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/characters/{characterId}/sheet")
@RequiredArgsConstructor
public class SheetController {

    private final SheetService sheetService;
    private final SheetRollService rollService;
    private final SheetPlayService playService;
    private final CampaignService campaignService;
    private final UserService userService;

    @Operation(summary = "The sheet; another player's character shows only its public part")
    @GetMapping
    public SheetResponse getSheet(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            Authentication authentication
    ) {
        User user = userService.getUserEntityByUsername(authentication.getName());
        CampaignAccess access = campaignService.getAccess(campaignId, user);
        return sheetService.getSheet(characterId, access.campaign(), user, access.role());
    }

    @Operation(summary = "Change some fields of the sheet (its player, or a GM)")
    @PatchMapping
    public SheetResponse updateSheet(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            @Valid @RequestBody UpdateSheetRequest request,
            Authentication authentication
    ) {
        User user = userService.getUserEntityByUsername(authentication.getName());
        CampaignAccess access = campaignService.getAccess(campaignId, user);
        return sheetService.updateSheet(characterId, request, access.campaign(), user, access.role());
    }

    @Operation(summary = "Roll a value of the sheet into the live chat (its player, or a GM)",
            description = "The server works out the dice from the saved sheet. 409 when no live session is running, "
                    + "or the sheet isn't the one on the page any more")
    @PostMapping("/rolls")
    @RateLimited({Limit.CHAT, Limit.CHAT_STEADY})
    @ResponseStatus(HttpStatus.CREATED)
    public SheetRollResponse roll(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            @Valid @RequestBody SheetRollRequest request,
            Authentication authentication
    ) {
        User user = userService.getUserEntityByUsername(authentication.getName());
        return rollService.roll(characterId, request, campaignService.getAccess(campaignId, user), user);
    }

    @Operation(summary = "Change something during play, without editing the sheet (its player, or a GM)",
            description = "Hit points, slots, tracks, conditions: what the template allows. 409 when nothing is left to take, "
                    + "or what was shown has changed")
    @PostMapping("/play")
    public SheetResponse play(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            @Valid @RequestBody SheetPlayRequest request,
            Authentication authentication
    ) {
        User user = userService.getUserEntityByUsername(authentication.getName());
        return playService.play(characterId, request, campaignService.getAccess(campaignId, user), user);
    }

    @Operation(summary = "What a rest of the sheet's template would give back now (its player, or a GM)")
    @GetMapping("/rests/{rest}")
    public SheetRestResponse previewRest(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            @PathVariable String rest,
            Authentication authentication
    ) {
        User user = userService.getUserEntityByUsername(authentication.getName());
        return playService.preview(characterId, rest, campaignService.getAccess(campaignId, user), user);
    }

    @Operation(summary = "Take a rest (its player, or a GM)",
            description = "409 when it would give back something else than what was shown")
    @PostMapping("/rests/{rest}")
    public SheetResponse rest(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            @PathVariable String rest,
            @Valid @RequestBody SheetRestRequest request,
            Authentication authentication
    ) {
        User user = userService.getUserEntityByUsername(authentication.getName());
        return playService.rest(characterId, rest, request, campaignService.getAccess(campaignId, user), user);
    }

    @Operation(summary = "Give the character another template (its player, or a GM)",
            description = "What was filled in on the old one is kept, and comes back with it")
    @PutMapping("/template")
    public SheetResponse changeTemplate(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(PlayerCharacter.class) Long characterId,
            @Valid @RequestBody ChangeTemplateRequest request,
            Authentication authentication
    ) {
        User user = userService.getUserEntityByUsername(authentication.getName());
        CampaignAccess access = campaignService.getAccess(campaignId, user);
        return sheetService.changeTemplate(characterId, request.templateId(), access.campaign(), user, access.role());
    }
}
