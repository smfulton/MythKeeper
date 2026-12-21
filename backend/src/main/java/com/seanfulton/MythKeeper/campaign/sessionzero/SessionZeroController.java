package com.seanfulton.MythKeeper.campaign.sessionzero;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.sessionzero.SessionZeroDtos.AcceptRequest;
import com.seanfulton.MythKeeper.campaign.sessionzero.SessionZeroDtos.SessionZeroRequest;
import com.seanfulton.MythKeeper.campaign.sessionzero.SessionZeroDtos.SessionZeroResponse;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Session zero", description = "Tone, house rules and expectations the table accepts before play")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/session-zero")
@RequiredArgsConstructor
public class SessionZeroController {

    private final SessionZeroService service;

    private final CampaignService campaignService;

    private final UserService userService;

    @Operation(summary = "Session zero, my answer, and (for GMs) everyone's. Version 0: nothing written yet")
    @GetMapping
    public SessionZeroResponse get(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        User user = userService.getUserEntityByUsername(authentication.getName());
        return service.get(campaignService.getAccess(campaignId, user), user);
    }

    @Operation(summary = "Write it (OWNER/DM). A change asks everyone to accept again unless askAgain is false; "
            + "409 when it changed since the given version")
    @PutMapping
    public SessionZeroResponse write(@PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody SessionZeroRequest request, Authentication authentication) {
        User user = userService.getUserEntityByUsername(authentication.getName());
        return service.write(request, campaignService.getAccess(campaignId, user), user);
    }

    @Operation(summary = "Accept the version I read; 409 when it changed since")
    @PostMapping("/accept")
    public SessionZeroResponse accept(@PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody AcceptRequest request, Authentication authentication) {
        User user = userService.getUserEntityByUsername(authentication.getName());
        return service.accept(request.version(), campaignService.getAccess(campaignId, user), user);
    }
}
