package com.seanfulton.MythKeeper.campaign.live.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.live.dto.LiveMessageResponse;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveStateResponse;
import com.seanfulton.MythKeeper.campaign.live.dto.PostLiveMessageRequest;
import com.seanfulton.MythKeeper.campaign.live.dto.StartLiveSessionRequest;
import com.seanfulton.MythKeeper.campaign.live.service.LiveSessionService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Live session", description = "Live chat, dice and notes while playing (updates pushed over /ws)")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/live")
@RequiredArgsConstructor
public class LiveSessionController {

    private final LiveSessionService liveService;

    private final CampaignService campaignService;

    private final UserService userService;

    @Operation(summary = "The running live session (or null) and the recent messages I may read")
    @GetMapping
    public LiveStateResponse getState(@PathVariable Long campaignId, Authentication authentication) {
        User user = currentUser(authentication);
        return liveService.getState(access(campaignId, user), user);
    }

    @Operation(summary = "Start a live session (OWNER/DM); continues an existing session log entry or creates the next one")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LiveStateResponse start(
            @PathVariable Long campaignId,
            @Valid @RequestBody StartLiveSessionRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return liveService.start(request, access(campaignId, user), user);
    }

    @Operation(summary = "End the live session (OWNER/DM)")
    @PostMapping("/end")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void end(@PathVariable Long campaignId, Authentication authentication) {
        User user = currentUser(authentication);
        liveService.end(access(campaignId, user), user);
    }

    @Operation(summary = "Post chat or a command: /roll, /gmroll, /note (private), /pubnote, /dmnote (OWNER/DM)")
    @PostMapping("/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public LiveMessageResponse post(
            @PathVariable Long campaignId,
            @Valid @RequestBody PostLiveMessageRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return liveService.post(request.text(), access(campaignId, user), user);
    }

    private CampaignAccess access(Long campaignId, User user) {
        return campaignService.getAccess(campaignId, user);
    }

    private User currentUser(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
