package com.seanfulton.MythKeeper.campaign.session.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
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

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.live.dto.SessionChatResponse;
import com.seanfulton.MythKeeper.campaign.live.dto.SessionRecapResponse;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessage;
import com.seanfulton.MythKeeper.campaign.live.service.LiveSessionService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.campaign.session.dto.GameSessionRequest;
import com.seanfulton.MythKeeper.campaign.session.dto.GameSessionResponse;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.campaign.session.service.GameSessionService;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Sessions", description = "The campaign session log")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/sessions")
@RequiredArgsConstructor
public class GameSessionController {

    private final GameSessionService gameSessionService;

    private final LiveSessionService liveSessionService;

    private final CampaignService campaignService;

    private final UserService userService;

    @GetMapping
    public List<GameSessionResponse> getSessions(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        return gameSessionService.getSessions(access(campaignId, currentUser(authentication)));
    }

    @GetMapping("/{sessionId}")
    public GameSessionResponse getSession(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(GameSession.class) Long sessionId,
            Authentication authentication
    ) {
        return gameSessionService.getSession(sessionId, access(campaignId, currentUser(authentication)));
    }

    @Operation(summary = "The chat, rolls and notes played live under this entry that I may read: the newest 100, or those before a message")
    @GetMapping("/{sessionId}/messages")
    public SessionChatResponse getSessionChat(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(GameSession.class) Long sessionId,
            @RequestParam(required = false) @PublicId(LiveMessage.class) Long before,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return liveSessionService.getSessionChat(sessionId, before, access(campaignId, user), user);
    }

    @Operation(summary = "A draft of the summary from the entry's /pubnote lines (GM); nothing is saved")
    @GetMapping("/{sessionId}/recap")
    public SessionRecapResponse draftRecap(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(GameSession.class) Long sessionId,
            Authentication authentication
    ) {
        return liveSessionService.draftRecap(sessionId, access(campaignId, currentUser(authentication)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GameSessionResponse createSession(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody GameSessionRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return gameSessionService.createSession(request, access(campaignId, user), user);
    }

    @PutMapping("/{sessionId}")
    public GameSessionResponse updateSession(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(GameSession.class) Long sessionId,
            @Valid @RequestBody GameSessionRequest request,
            Authentication authentication
    ) {
        return gameSessionService.updateSession(sessionId, request, access(campaignId, currentUser(authentication)));
    }

    @DeleteMapping("/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSession(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(GameSession.class) Long sessionId,
            Authentication authentication
    ) {
        gameSessionService.deleteSession(sessionId, access(campaignId, currentUser(authentication)));
    }

    private CampaignAccess access(Long campaignId, User user) {
        return campaignService.getAccess(campaignId, user);
    }

    private User currentUser(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
