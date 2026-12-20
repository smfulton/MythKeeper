package com.seanfulton.MythKeeper.campaign.schedule.controller;

import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.schedule.dto.*;
import com.seanfulton.MythKeeper.campaign.schedule.entity.SchedulePoll;
import com.seanfulton.MythKeeper.campaign.schedule.entity.SchedulePollOption;
import com.seanfulton.MythKeeper.campaign.schedule.entity.ScheduledSession;
import com.seanfulton.MythKeeper.campaign.schedule.service.SchedulePollService;
import com.seanfulton.MythKeeper.campaign.schedule.service.ScheduledSessionService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

@Tag(name = "Schedule", description = "Planned sessions, who is coming, and polls for a date. All times are UTC instants")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/schedule")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduledSessionService sessionService;

    private final SchedulePollService pollService;

    private final CampaignService campaignService;

    private final UserService userService;

    @Operation(summary = "The sessions that aren't over yet, soonest first, and the open polls, with every member's answers")
    @GetMapping
    public ScheduleResponse get(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        CampaignAccess access = access(campaignId, authentication);
        return new ScheduleResponse(sessionService.list(access), pollService.list(access));
    }

    @Operation(summary = "Plan a session (OWNER/DM)")
    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public ScheduledSessionResponse create(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody ScheduledSessionRequest request,
            Authentication authentication
    ) {
        return sessionService.create(request, access(campaignId, authentication), user(authentication));
    }

    @Operation(summary = "Change a planned session (OWNER/DM). Another start clears everyone's answers")
    @PutMapping("/sessions/{sessionId}")
    public ScheduledSessionResponse update(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(ScheduledSession.class) Long sessionId,
            @Valid @RequestBody ScheduledSessionRequest request,
            Authentication authentication
    ) {
        return sessionService.update(sessionId, request, access(campaignId, authentication), user(authentication));
    }

    @Operation(summary = "Cancel a planned session (OWNER/DM)")
    @DeleteMapping("/sessions/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(ScheduledSession.class) Long sessionId,
            Authentication authentication
    ) {
        sessionService.cancel(sessionId, access(campaignId, authentication), user(authentication));
    }

    @Operation(summary = "Say whether I'm coming (any member, only for themself). 409 if the date has changed since")
    @PutMapping("/sessions/{sessionId}/answer")
    public ScheduledSessionResponse answer(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(ScheduledSession.class) Long sessionId,
            @Valid @RequestBody SessionAnswerRequest request,
            Authentication authentication
    ) {
        User user = user(authentication);
        return sessionService.answer(sessionId, request, campaignService.getAccess(campaignId, user), user);
    }

    @Operation(summary = "One planned session as a calendar file (.ics)")
    @GetMapping("/sessions/{sessionId}/calendar")
    public ResponseEntity<byte[]> calendar(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(ScheduledSession.class) Long sessionId,
            Authentication authentication
    ) {
        String file = sessionService.calendar(sessionId, access(campaignId, authentication));
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "calendar", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"session.ics\"")
                .body(file.getBytes(StandardCharsets.UTF_8));
    }

    @Operation(summary = "Ask which dates suit the members (OWNER/DM)")
    @PostMapping("/polls")
    @ResponseStatus(HttpStatus.CREATED)
    public SchedulePollResponse createPoll(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody SchedulePollRequest request,
            Authentication authentication
    ) {
        return pollService.create(request, access(campaignId, authentication), user(authentication));
    }

    @Operation(summary = "Change a poll (OWNER/DM). Dates that stay keep their votes")
    @PutMapping("/polls/{pollId}")
    public SchedulePollResponse updatePoll(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(SchedulePoll.class) Long pollId,
            @Valid @RequestBody SchedulePollRequest request,
            Authentication authentication
    ) {
        return pollService.update(pollId, request, access(campaignId, authentication));
    }

    @Operation(summary = "Delete a poll without picking a date (OWNER/DM)")
    @DeleteMapping("/polls/{pollId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePoll(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(SchedulePoll.class) Long pollId,
            Authentication authentication
    ) {
        pollService.delete(pollId, access(campaignId, authentication));
    }

    @Operation(summary = "Say whether one date suits me (any member, only for themself)")
    @PutMapping("/polls/{pollId}/options/{optionId}/vote")
    public SchedulePollResponse vote(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(SchedulePoll.class) Long pollId,
            @PathVariable @PublicId(SchedulePollOption.class) Long optionId,
            @RequestBody PollVoteRequest request,
            Authentication authentication
    ) {
        User user = user(authentication);
        return pollService.vote(pollId, optionId, request, campaignService.getAccess(campaignId, user), user);
    }

    @Operation(summary = "Plan the session on this date (OWNER/DM): its votes become the answers and the poll is deleted")
    @PostMapping("/polls/{pollId}/options/{optionId}/pick")
    @ResponseStatus(HttpStatus.CREATED)
    public ScheduledSessionResponse pick(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(SchedulePoll.class) Long pollId,
            @PathVariable @PublicId(SchedulePollOption.class) Long optionId,
            Authentication authentication
    ) {
        return pollService.pick(pollId, optionId, access(campaignId, authentication), user(authentication));
    }

    private CampaignAccess access(Long campaignId, Authentication authentication) {
        return campaignService.getAccess(campaignId, user(authentication));
    }

    private User user(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
