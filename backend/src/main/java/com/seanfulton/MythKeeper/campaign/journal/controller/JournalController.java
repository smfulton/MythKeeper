package com.seanfulton.MythKeeper.campaign.journal.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.journal.dto.JournalEntryRequest;
import com.seanfulton.MythKeeper.campaign.journal.dto.JournalEntryResponse;
import com.seanfulton.MythKeeper.campaign.journal.entity.JournalEntry;
import com.seanfulton.MythKeeper.campaign.journal.service.JournalService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

@Tag(name = "Journal", description = "Members' own journals: private entries only their author sees, and shared ones the table reads")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/journal")
@RequiredArgsConstructor
public class JournalController {

    private final JournalService service;

    private final CampaignService campaignService;

    private final UserService userService;

    @Operation(summary = "My entries and everyone's shared ones, newest first")
    @GetMapping
    public List<JournalEntryResponse> list(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        User user = user(authentication);
        return service.list(access(campaignId, user), user);
    }

    @Operation(summary = "Write an entry, private or shared")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public JournalEntryResponse create(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody JournalEntryRequest request,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.create(request, access(campaignId, user), user);
    }

    @Operation(summary = "Change my entry, or share it or make it private")
    @PutMapping("/{entryId}")
    public JournalEntryResponse update(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(JournalEntry.class) Long entryId,
            @Valid @RequestBody JournalEntryRequest request,
            Authentication authentication
    ) {
        User user = user(authentication);
        return service.update(entryId, request, access(campaignId, user), user);
    }

    @Operation(summary = "Delete my entry")
    @DeleteMapping("/{entryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(JournalEntry.class) Long entryId,
            Authentication authentication
    ) {
        User user = user(authentication);
        service.delete(entryId, access(campaignId, user), user);
    }

    private CampaignAccess access(Long campaignId, User user) {
        return campaignService.getAccess(campaignId, user);
    }

    private User user(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
