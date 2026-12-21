package com.seanfulton.MythKeeper.campaign.lifecycle;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.seanfulton.MythKeeper.campaign.dto.CampaignResponse;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignStatus;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.common.ratelimit.Limit;
import com.seanfulton.MythKeeper.common.ratelimit.RateLimited;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import lombok.RequiredArgsConstructor;

@Tag(name = "Campaign lifecycle", description = "Complete or archive a campaign (read-only), open it again, hand it to another member, or start a new one from it")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}")
@RequiredArgsConstructor
public class CampaignLifecycleController {

    public record StatusRequest(@NotNull(message = "Choose a status") CampaignStatus status) {}

    public record TransferRequest(@NotBlank(message = "Choose a member") String username) {}

    /** {@code name}: blank for "<name> (copy)". */
    public record DuplicateRequest(@Size(max = 255, message = "Campaign name must be 255 characters or fewer") String name) {}

    private final CampaignLifecycleService service;

    private final UserService userService;

    @Operation(summary = "Complete, archive or open again (owner). Completed and archived campaigns are read-only")
    @PutMapping("/status")
    public CampaignResponse setStatus(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody StatusRequest request,
            Authentication authentication
    ) {
        return service.setStatus(campaignId, request.status(), user(authentication));
    }

    @Operation(summary = "Hand the campaign to another member (owner). The old owner stays on as a DM")
    @PostMapping("/transfer")
    public CampaignResponse transfer(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody TransferRequest request,
            Authentication authentication
    ) {
        return service.transfer(campaignId, request.username().strip(), user(authentication));
    }

    @Operation(summary = "Start a new campaign of mine from this one's settings and prepared world (OWNER/DM)")
    @PostMapping("/duplicate")
    @RateLimited(Limit.HEAVY)
    @ResponseStatus(HttpStatus.CREATED)
    public CampaignResponse duplicate(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody DuplicateRequest request,
            Authentication authentication
    ) {
        return service.duplicate(campaignId, request.name(), user(authentication));
    }

    private User user(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
