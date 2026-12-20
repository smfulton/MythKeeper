package com.seanfulton.MythKeeper.campaign.safety.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.safety.dto.SafetyTopicRequest;
import com.seanfulton.MythKeeper.campaign.safety.dto.SafetyTopicResponse;
import com.seanfulton.MythKeeper.campaign.safety.entity.SafetyTopic;
import com.seanfulton.MythKeeper.campaign.safety.service.SafetyTopicService;
import com.seanfulton.MythKeeper.campaign.safety.service.XCardService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

@Tag(name = "Safety tools", description = "Lines, veils and the anonymous X-card")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}")
@RequiredArgsConstructor
public class SafetyController {

    private final SafetyTopicService topicService;

    private final XCardService xCardService;

    private final CampaignService campaignService;

    private final UserService userService;

    @Operation(summary = "The lines and veils, the same for every member")
    @GetMapping("/safety")
    public List<SafetyTopicResponse> list(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        return topicService.list(access(campaignId, authentication));
    }

    @Operation(summary = "Add a line or a veil (any member). Who added it is neither stored nor told to anyone")
    @PostMapping("/safety")
    @ResponseStatus(HttpStatus.CREATED)
    public SafetyTopicResponse add(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody SafetyTopicRequest request,
            Authentication authentication
    ) {
        return topicService.add(request, access(campaignId, authentication).campaign());
    }

    @Operation(summary = "Change a line or veil (OWNER/DM)")
    @PutMapping("/safety/{topicId}")
    public SafetyTopicResponse update(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(SafetyTopic.class) Long topicId,
            @Valid @RequestBody SafetyTopicRequest request,
            Authentication authentication
    ) {
        return topicService.update(topicId, request, access(campaignId, authentication));
    }

    @Operation(summary = "Delete a line or veil (OWNER/DM)")
    @DeleteMapping("/safety/{topicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(SafetyTopic.class) Long topicId,
            Authentication authentication
    ) {
        topicService.delete(topicId, access(campaignId, authentication));
    }

    @Operation(summary = "Tap the X-card: the GMs learn that someone did, never who. Needs a running session; always the same answer")
    @PostMapping("/live/x-card")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void tap(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        xCardService.tap(access(campaignId, authentication).campaign());
    }

    @Operation(summary = "A GM has seen this tap: don't show it again on the next load (OWNER/DM)")
    @DeleteMapping("/live/x-card/{tap}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void close(@PathVariable @PublicId(Campaign.class) Long campaignId, @PathVariable String tap, Authentication authentication) {
        xCardService.close(tap, access(campaignId, authentication));
    }

    private CampaignAccess access(Long campaignId, Authentication authentication) {
        return campaignService.getAccess(campaignId, userService.getUserEntityByUsername(authentication.getName()));
    }
}
