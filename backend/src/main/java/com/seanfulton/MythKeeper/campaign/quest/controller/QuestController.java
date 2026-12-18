package com.seanfulton.MythKeeper.campaign.quest.controller;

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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.campaign.quest.dto.QuestRequest;
import com.seanfulton.MythKeeper.campaign.quest.dto.QuestResponse;
import com.seanfulton.MythKeeper.campaign.quest.entity.Quest;
import com.seanfulton.MythKeeper.campaign.quest.service.QuestService;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Quests", description = "Quests and plot threads")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/quests")
@RequiredArgsConstructor
public class QuestController {

    private final QuestService questService;

    private final CampaignService campaignService;

    private final UserService userService;

    @GetMapping
    public List<QuestResponse> getQuests(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        return questService.getQuests(access(campaignId, currentUser(authentication)));
    }

    @GetMapping("/{questId}")
    public QuestResponse getQuest(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Quest.class) Long questId,
            Authentication authentication
    ) {
        return questService.getQuest(questId, access(campaignId, currentUser(authentication)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public QuestResponse createQuest(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody QuestRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return questService.createQuest(request, access(campaignId, user), user);
    }

    @PutMapping("/{questId}")
    public QuestResponse updateQuest(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Quest.class) Long questId,
            @Valid @RequestBody QuestRequest request,
            Authentication authentication
    ) {
        return questService.updateQuest(questId, request, access(campaignId, currentUser(authentication)));
    }

    @DeleteMapping("/{questId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteQuest(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Quest.class) Long questId,
            Authentication authentication
    ) {
        questService.deleteQuest(questId, access(campaignId, currentUser(authentication)));
    }

    private CampaignAccess access(Long campaignId, User user) {
        return campaignService.getAccess(campaignId, user);
    }

    private User currentUser(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
