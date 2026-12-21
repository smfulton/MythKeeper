package com.seanfulton.MythKeeper.campaign.live.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveSessionResponse;
import com.seanfulton.MythKeeper.campaign.live.dto.ShowMapRequest;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveMessageResponse;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveStateResponse;
import com.seanfulton.MythKeeper.campaign.live.dto.MeasureRequest;
import com.seanfulton.MythKeeper.campaign.live.dto.PingRequest;
import com.seanfulton.MythKeeper.campaign.live.dto.PostLiveMessageRequest;
import com.seanfulton.MythKeeper.campaign.live.dto.SpeakerOption;
import com.seanfulton.MythKeeper.campaign.live.dto.StartLiveSessionRequest;
import com.seanfulton.MythKeeper.campaign.live.dto.ViewRequest;
import com.seanfulton.MythKeeper.campaign.live.service.LiveSessionService;
import com.seanfulton.MythKeeper.campaign.live.service.LiveSignalService;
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

@Tag(name = "Live session", description = "Live chat, dice and notes while playing (updates pushed over /ws)")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/live")
@RequiredArgsConstructor
public class LiveSessionController {

    private final LiveSessionService liveService;

    private final LiveSignalService signalService;

    private final CampaignService campaignService;

    private final UserService userService;

    @Operation(summary = "The running live session (or null) and the recent messages I may read")
    @GetMapping
    public LiveStateResponse getState(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        User user = currentUser(authentication);
        return liveService.getState(access(campaignId, user), user);
    }

    @Operation(summary = "Start a live session (OWNER/DM); continues an existing session log entry or creates the next one")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LiveStateResponse start(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody StartLiveSessionRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return liveService.start(request, access(campaignId, user), user);
    }

    @Operation(summary = "End the live session (OWNER/DM)")
    @PostMapping("/end")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void end(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        User user = currentUser(authentication);
        liveService.end(access(campaignId, user), user);
    }

    @Operation(summary = "Ping a point on a map: the shown map pings everyone; a GM's other map pings only GMs. Not stored; 429 when too often")
    @PostMapping("/ping")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ping(@PathVariable @PublicId(Campaign.class) Long campaignId, @Valid @RequestBody PingRequest request, Authentication authentication) {
        User user = currentUser(authentication);
        signalService.ping(request, access(campaignId, user), user);
    }

    @Operation(summary = "Show a measurement (ruler or area) to whoever a ping on that map would reach. Not stored; 429 when too often")
    @PostMapping("/measure")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void measure(@PathVariable @PublicId(Campaign.class) Long campaignId, @Valid @RequestBody MeasureRequest request, Authentication authentication) {
        User user = currentUser(authentication);
        signalService.measure(request, access(campaignId, user), user);
    }

    @Operation(summary = "\"Look here\": move everyone's view of the shown map to the GM's (OWNER/DM). Not stored")
    @PostMapping("/view")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void view(@PathVariable @PublicId(Campaign.class) Long campaignId, @Valid @RequestBody ViewRequest request, Authentication authentication) {
        User user = currentUser(authentication);
        signalService.view(request, access(campaignId, user), user);
    }

    @Operation(summary = "Show a map to the table, or put it away with mapId null (OWNER/DM). Needs a running session")
    @PutMapping("/map")
    public LiveSessionResponse showMap(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @RequestBody ShowMapRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return liveService.showMap(request.mapId(), access(campaignId, user), user);
    }

    @Operation(summary = "Who I may speak as: myself, my characters here, and (OWNER/DM) every NPC")
    @GetMapping("/speakers")
    public List<SpeakerOption> speakers(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        User user = currentUser(authentication);
        return liveService.getSpeakers(access(campaignId, user), user);
    }

    @Operation(summary = "Post chat or a command: /roll, /gmroll, /selfroll, /w, /me, /note (private), /pubnote, /dmnote (OWNER/DM)")
    @PostMapping("/messages")
    @RateLimited({Limit.CHAT, Limit.CHAT_STEADY})
    @ResponseStatus(HttpStatus.CREATED)
    public LiveMessageResponse post(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody PostLiveMessageRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return liveService.post(request.text(), request.speakAs(), access(campaignId, user), user);
    }

    private CampaignAccess access(Long campaignId, User user) {
        return campaignService.getAccess(campaignId, user);
    }

    private User currentUser(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
