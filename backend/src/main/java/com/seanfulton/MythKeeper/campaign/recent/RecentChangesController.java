package com.seanfulton.MythKeeper.campaign.recent;

import java.time.Instant;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

@Tag(name = "Since last session", description = "What changed in a campaign since its last live session, as the reader may see it")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/since-last-session")
@RequiredArgsConstructor
public class RecentChangesController {

    private final RecentChangesService service;

    private final CampaignService campaignService;

    private final UserService userService;

    @Operation(summary = "New and changed sessions, quests, NPCs, locations, handouts given to me, loot, awards and others' shared journal entries, newest first. "
            + "Since the last live session ended (or the last 14 days), or since a chosen time (ISO-8601, within a year)")
    @GetMapping
    public RecentChangesResponse get(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @RequestParam(required = false) Instant since,
            Authentication authentication
    ) {
        User user = userService.getUserEntityByUsername(authentication.getName());
        return service.get(since, campaignService.getAccess(campaignId, user), user);
    }
}
