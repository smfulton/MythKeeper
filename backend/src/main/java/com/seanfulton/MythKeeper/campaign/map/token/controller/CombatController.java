package com.seanfulton.MythKeeper.campaign.map.token.controller;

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

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.token.dto.CombatResponse;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MapTokenResponse;
import com.seanfulton.MythKeeper.campaign.map.token.dto.NextTurnRequest;
import com.seanfulton.MythKeeper.campaign.map.token.dto.RollInitiativeRequest;
import com.seanfulton.MythKeeper.campaign.map.token.service.CombatService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Combat", description = "Initiative order and turns on a map")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/maps/{mapId}/combat")
@RequiredArgsConstructor
public class CombatController {

    private final CombatService combatService;
    private final CampaignService campaignService;
    private final UserService userService;

    @Operation(summary = "The round and whose turn it is (players: only for the map shown live)")
    @GetMapping
    public CombatResponse get(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            Authentication authentication
    ) {
        return combatService.get(mapId, access(campaignId, currentUser(authentication)), currentUser(authentication));
    }

    @Operation(summary = "Roll initiative (OWNER/DM: any tokens; players: their own character, once)")
    @PostMapping("/roll")
    public List<MapTokenResponse> roll(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @Valid @RequestBody RollInitiativeRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return combatService.roll(mapId, request, access(campaignId, user), user);
    }

    @Operation(summary = "Start combat: round 1, the highest initiative acts (OWNER/DM)")
    @PostMapping("/start")
    public CombatResponse start(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            Authentication authentication
    ) {
        return combatService.start(mapId, access(campaignId, currentUser(authentication)));
    }

    @Operation(summary = "End the current turn (OWNER/DM, or the player whose turn it is)")
    @PostMapping("/next")
    public CombatResponse next(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @RequestBody NextTurnRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return combatService.next(mapId, request, access(campaignId, user), user);
    }

    @Operation(summary = "Go back one turn (OWNER/DM)")
    @PostMapping("/previous")
    public CombatResponse previous(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            Authentication authentication
    ) {
        return combatService.previous(mapId, access(campaignId, currentUser(authentication)));
    }

    @Operation(summary = "End combat and clear everyone's initiative (OWNER/DM)")
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void end(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            Authentication authentication
    ) {
        combatService.end(mapId, access(campaignId, currentUser(authentication)));
    }

    private CampaignAccess access(Long campaignId, User user) {
        return campaignService.getAccess(campaignId, user);
    }

    private User currentUser(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
