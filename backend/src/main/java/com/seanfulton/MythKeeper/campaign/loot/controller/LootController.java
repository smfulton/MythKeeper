package com.seanfulton.MythKeeper.campaign.loot.controller;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.loot.dto.*;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootCurrency;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootItem;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootTreasure;
import com.seanfulton.MythKeeper.campaign.loot.service.LootService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

@Tag(name = "Loot", description = "The party's stash, what each character carries of it, splitting money, and treasures the GMs prepare. "
        + "Every change answers with the whole loot as it is now")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/loot")
@RequiredArgsConstructor
public class LootController {

    private final LootService service;

    private final CampaignService campaignService;

    private final UserService userService;

    @Operation(summary = "The stash, what each character carries, the currencies and the log. GMs also get the treasures and GM notes")
    @GetMapping
    public LootResponse get(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        User user = user(authentication);
        return service.get(access(campaignId, user), user);
    }

    @Operation(summary = "Add an item to the stash or to my character (GMs: anywhere). More of the same thing joins what is there")
    @PostMapping("/items")
    public LootResponse addItem(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody AddLootItemRequest request,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.addItem(request, access(campaignId, user), user);
    }

    @Operation(summary = "Change an item's name and notes")
    @PutMapping("/items/{itemId}")
    public LootResponse editItem(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(LootItem.class) Long itemId,
            @Valid @RequestBody EditLootItemRequest request,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.editItem(itemId, request, access(campaignId, user), user);
    }

    @Operation(summary = "More or fewer of an item; none left removes it. 409 if someone else was faster")
    @PostMapping("/items/{itemId}/change")
    public LootResponse changeItem(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(LootItem.class) Long itemId,
            @Valid @RequestBody ChangeLootItemRequest request,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.changeItem(itemId, request, access(campaignId, user), user);
    }

    @Operation(summary = "Take an item from the stash, put it back, or give it to another character: all of it or some")
    @PostMapping("/items/{itemId}/move")
    public LootResponse moveItem(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(LootItem.class) Long itemId,
            @Valid @RequestBody MoveLootItemRequest request,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.moveItem(itemId, request, access(campaignId, user), user);
    }

    @Operation(summary = "Add or spend money. 409 if there isn't enough")
    @PostMapping("/money/change")
    public LootResponse changeMoney(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody ChangeLootMoneyRequest request,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.changeMoney(request, access(campaignId, user), user);
    }

    @Operation(summary = "Move money between the stash and characters")
    @PostMapping("/money/move")
    public LootResponse moveMoney(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody MoveLootMoneyRequest request,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.moveMoney(request, access(campaignId, user), user);
    }

    @Operation(summary = "Split money from the stash evenly between characters. What doesn't divide stays in the stash")
    @PostMapping("/split")
    public LootResponse split(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody SplitLootRequest request,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.split(request, access(campaignId, user), user);
    }

    @Operation(summary = "Add a kind of money this campaign counts (OWNER/DM)")
    @PostMapping("/currencies")
    public LootResponse addCurrency(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody LootNameRequest request,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.addCurrency(request, access(campaignId, user), user);
    }

    @Operation(summary = "Rename a currency (OWNER/DM)")
    @PutMapping("/currencies/{currencyId}")
    public LootResponse renameCurrency(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(LootCurrency.class) Long currencyId,
            @Valid @RequestBody LootNameRequest request,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.renameCurrency(currencyId, request, access(campaignId, user), user);
    }

    @Operation(summary = "Delete a currency that nobody has any of (OWNER/DM)")
    @DeleteMapping("/currencies/{currencyId}")
    public LootResponse deleteCurrency(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(LootCurrency.class) Long currencyId,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.deleteCurrency(currencyId, access(campaignId, user), user);
    }

    @Operation(summary = "Prepare a treasure that only GMs see (OWNER/DM)")
    @PostMapping("/treasures")
    public LootResponse addTreasure(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody LootNameRequest request,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.addTreasure(request, access(campaignId, user), user);
    }

    @Operation(summary = "Rename a treasure (OWNER/DM)")
    @PutMapping("/treasures/{treasureId}")
    public LootResponse renameTreasure(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(LootTreasure.class) Long treasureId,
            @Valid @RequestBody LootNameRequest request,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.renameTreasure(treasureId, request, access(campaignId, user), user);
    }

    @Operation(summary = "Delete a treasure with everything in it (OWNER/DM)")
    @DeleteMapping("/treasures/{treasureId}")
    public LootResponse deleteTreasure(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(LootTreasure.class) Long treasureId,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.deleteTreasure(treasureId, access(campaignId, user), user);
    }

    @Operation(summary = "Give a treasure to the party (OWNER/DM): what is in it goes to the stash")
    @PostMapping("/treasures/{treasureId}/give-out")
    public LootResponse giveOut(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(LootTreasure.class) Long treasureId,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.giveOut(treasureId, access(campaignId, user), user);
    }

    private CampaignAccess access(Long campaignId, User user) {
        return campaignService.getAccess(campaignId, user);
    }

    private User user(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
