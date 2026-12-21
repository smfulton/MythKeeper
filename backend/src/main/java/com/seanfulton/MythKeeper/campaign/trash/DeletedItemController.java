package com.seanfulton.MythKeeper.campaign.trash;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.campaign.trash.DeletedItemService.DeletedItemResponse;
import com.seanfulton.MythKeeper.campaign.trash.DeletedItemService.RestoredResponse;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Recently deleted", description = "Deleted NPCs, quests, locations and session log entries, kept 30 days (OWNER/DM)")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/deleted")
@RequiredArgsConstructor
public class DeletedItemController {

    private final DeletedItemService service;

    private final CampaignService campaignService;

    private final UserService userService;

    @Operation(summary = "What was deleted in the last 30 days, newest first, with what won't come back")
    @GetMapping
    public List<DeletedItemResponse> list(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        return service.list(access(campaignId, authentication));
    }

    @Operation(summary = "Bring it back with its old link, and point back at it what pointed at it. 404 when it's gone")
    @PostMapping("/{itemId}/restore")
    public RestoredResponse restore(@PathVariable @PublicId(Campaign.class) Long campaignId, @PathVariable String itemId,
            Authentication authentication) {
        return service.restore(itemId, access(campaignId, authentication));
    }

    @Operation(summary = "Delete it for good")
    @DeleteMapping("/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void purge(@PathVariable @PublicId(Campaign.class) Long campaignId, @PathVariable String itemId, Authentication authentication) {
        service.purge(itemId, access(campaignId, authentication));
    }

    private CampaignAccess access(Long campaignId, Authentication authentication) {
        return campaignService.getAccess(campaignId, userService.getUserEntityByUsername(authentication.getName()));
    }
}
