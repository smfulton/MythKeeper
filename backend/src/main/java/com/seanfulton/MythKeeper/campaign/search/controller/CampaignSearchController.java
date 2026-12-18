package com.seanfulton.MythKeeper.campaign.search.controller;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.search.dto.SearchResult;
import com.seanfulton.MythKeeper.campaign.search.service.CampaignSearchService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

@Tag(name = "Search", description = "Search within a campaign")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/search")
@RequiredArgsConstructor
public class CampaignSearchController {

    private final CampaignSearchService searchService;

    private final CampaignService campaignService;

    private final UserService userService;

    @Operation(summary = "Search sessions, quests, NPCs, locations and characters (2–100 characters; up to 30 results)")
    @GetMapping
    public List<SearchResult> search(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @RequestParam("q") String query,
            Authentication authentication
    ) {
        var user = userService.getUserEntityByUsername(authentication.getName());
        return searchService.search(query, campaignService.getAccess(campaignId, user));
    }
}
