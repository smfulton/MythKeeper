package com.seanfulton.MythKeeper.campaign.handout.controller;

import java.util.List;

import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.handout.dto.HandoutResponse;
import com.seanfulton.MythKeeper.campaign.handout.dto.ShowHandoutRequest;
import com.seanfulton.MythKeeper.campaign.handout.entity.Handout;
import com.seanfulton.MythKeeper.campaign.handout.service.HandoutService;
import com.seanfulton.MythKeeper.campaign.image.ImageFile;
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

@Tag(name = "Handouts", description = "Pictures and texts the GMs show to everyone or to chosen players")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/handouts")
@RequiredArgsConstructor
public class HandoutController {

    private final HandoutService handoutService;

    private final CampaignService campaignService;

    private final UserService userService;

    @Operation(summary = "List handouts, newest first (players get only those they were shown)")
    @GetMapping
    public List<HandoutResponse> list(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        User user = currentUser(authentication);
        return handoutService.list(campaignService.getAccess(campaignId, user), user);
    }

    @Operation(summary = "Add a handout: a text, a picture (PNG, JPEG or WebP) or both; nobody is shown it yet (OWNER/DM)")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RateLimited(Limit.UPLOAD)
    @ResponseStatus(HttpStatus.CREATED)
    public HandoutResponse create(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String body,
            @RequestParam(required = false) MultipartFile file,
            Authentication authentication
    ) {
        return handoutService.create(title, body, bytes(file), access(campaignId, authentication));
    }

    @Operation(summary = "One handout")
    @GetMapping("/{handoutId}")
    public HandoutResponse get(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Handout.class) Long handoutId,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return handoutService.get(handoutId, campaignService.getAccess(campaignId, user), user);
    }

    @Operation(summary = "A handout's picture (send the bearer token; fetch it as a blob)")
    @GetMapping("/{handoutId}/image/{imageId}")
    public ResponseEntity<Resource> image(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Handout.class) Long handoutId,
            @PathVariable String imageId,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return handoutService.image(handoutId, imageId, campaignService.getAccess(campaignId, user), user).toResponse("handout");
    }

    @Operation(summary = "Change the title and text; a file replaces the picture, removeImage takes it away (OWNER/DM)")
    @PutMapping(path = "/{handoutId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RateLimited(Limit.UPLOAD)
    public HandoutResponse update(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Handout.class) Long handoutId,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String body,
            @RequestParam(required = false) MultipartFile file,
            @RequestParam(defaultValue = "false") boolean removeImage,
            Authentication authentication
    ) {
        return handoutService.update(handoutId, title, body, bytes(file), removeImage, access(campaignId, authentication));
    }

    @Operation(summary = "Set who has it: everyone, chosen players or nobody. It opens for those who are new (OWNER/DM)")
    @PutMapping("/{handoutId}/readers")
    public HandoutResponse show(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Handout.class) Long handoutId,
            @Valid @RequestBody ShowHandoutRequest request,
            Authentication authentication
    ) {
        return handoutService.show(handoutId, request, access(campaignId, authentication));
    }

    @Operation(summary = "Open it again on the live page of everyone who has it (OWNER/DM)")
    @PostMapping("/{handoutId}/show-again")
    @RateLimited(Limit.NOTIFY)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void showAgain(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Handout.class) Long handoutId,
            Authentication authentication
    ) {
        handoutService.showAgain(handoutId, access(campaignId, authentication));
    }

    @Operation(summary = "Delete a handout and its picture (OWNER/DM)")
    @DeleteMapping("/{handoutId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Handout.class) Long handoutId,
            Authentication authentication
    ) {
        handoutService.delete(handoutId, access(campaignId, authentication));
    }

    private static byte[] bytes(MultipartFile file) {
        return file == null ? null : ImageFile.bytes(file);
    }

    private CampaignAccess access(Long campaignId, Authentication authentication) {
        return campaignService.getAccess(campaignId, currentUser(authentication));
    }

    private User currentUser(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
