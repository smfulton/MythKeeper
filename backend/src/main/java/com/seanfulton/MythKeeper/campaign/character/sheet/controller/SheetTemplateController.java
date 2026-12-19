package com.seanfulton.MythKeeper.campaign.character.sheet.controller;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.character.sheet.dto.SheetTemplateResponse;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Character sheets")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/sheet-templates")
@RequiredArgsConstructor
public class SheetTemplateController {

    private final SheetTemplateService templates;
    private final CampaignService campaignService;
    private final UserService userService;

    @Operation(summary = "The templates a character of this campaign can have, the default one first")
    @GetMapping
    public List<SheetTemplateResponse> getTemplates(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            Authentication authentication
    ) {
        campaignService.getAccess(campaignId, userService.getUserEntityByUsername(authentication.getName()));
        return templates.choices().stream()
                .map(template -> new SheetTemplateResponse(template.getPublicId(), template.getName()))
                .toList();
    }
}
