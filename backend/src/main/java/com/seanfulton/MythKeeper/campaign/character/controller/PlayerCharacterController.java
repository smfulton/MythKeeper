package com.seanfulton.MythKeeper.campaign.character.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.seanfulton.MythKeeper.campaign.character.dto.CreatePlayerCharacterRequest;
import com.seanfulton.MythKeeper.campaign.character.dto.PlayerCharacterResponse;
import com.seanfulton.MythKeeper.campaign.character.service.PlayerCharacterService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/characters")
@RequiredArgsConstructor
public class PlayerCharacterController {

    private final PlayerCharacterService playerCharacterService;

    private final CampaignService campaignService;

    private final UserService userService;

    @PostMapping
    public PlayerCharacterResponse createCharacter(
            @PathVariable Long campaignId,
            @Valid @RequestBody CreatePlayerCharacterRequest request,
            Authentication authentication
    ) {

        User user =
                userService.getUserEntityByUsername(
                        authentication.getName()
                );

        Campaign campaign =
                campaignService.getCampaignEntityForUser(
                        campaignId,
                        user
                );

        return playerCharacterService.createCharacter(
                request,
                campaign,
                user
        );
    }

    @GetMapping
    public List<PlayerCharacterResponse> getCharacters(
            @PathVariable Long campaignId,
            Authentication authentication
    ) {

        User user =
                userService.getUserEntityByUsername(
                        authentication.getName()
                );

        Campaign campaign =
                campaignService.getCampaignEntityForUser(
                        campaignId,
                        user
                );

        return playerCharacterService.getCharacters(
                campaign
        );
    }
}