package com.seanfulton.MythKeeper.campaign.map.controller;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.List;

import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
import org.springframework.web.multipart.MultipartFile;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.map.dto.CampaignMapResponse;
import com.seanfulton.MythKeeper.campaign.map.dto.MapGrid;
import com.seanfulton.MythKeeper.campaign.map.dto.UpdateCampaignMapRequest;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.service.CampaignMapService;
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

@Tag(name = "Maps", description = "Map images for the live tabletop (OWNER/DM manage them)")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/maps")
@RequiredArgsConstructor
public class CampaignMapController {

    private final CampaignMapService mapService;

    private final CampaignService campaignService;

    private final UserService userService;

    @Operation(summary = "List maps (OWNER/DM; players get an empty list and see only the map shown live)")
    @GetMapping
    public List<CampaignMapResponse> list(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        return mapService.list(access(campaignId, authentication));
    }

    @Operation(summary = "Upload a map: a PNG, JPEG or WebP image, at most 15 MB and 8192 × 8192 (OWNER/DM)")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RateLimited(Limit.UPLOAD)
    @ResponseStatus(HttpStatus.CREATED)
    public CampaignMapResponse upload(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) @PublicId(Location.class) Long locationId,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        CampaignAccess access = campaignService.getAccess(campaignId, user);
        try {
            return mapService.upload(file.getBytes(), file.getOriginalFilename(), name, locationId, access, user);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @Operation(summary = "One map's details")
    @GetMapping("/{mapId}")
    public CampaignMapResponse get(@PathVariable @PublicId(Campaign.class) Long campaignId, @PathVariable @PublicId(CampaignMap.class) Long mapId, Authentication authentication) {
        return mapService.get(mapId, access(campaignId, authentication));
    }

    @Operation(summary = "The map image itself (send the bearer token; fetch it as a blob)")
    @GetMapping("/{mapId}/image")
    public ResponseEntity<Resource> image(@PathVariable @PublicId(Campaign.class) Long campaignId, @PathVariable @PublicId(CampaignMap.class) Long mapId, Authentication authentication) {
        CampaignMapService.MapImage image = mapService.image(mapId, access(campaignId, authentication));
        MediaType type = MediaType.parseMediaType(image.contentType());
        // A map's picture never changes (a new picture is a new map), so it can be cached.
        return ResponseEntity.ok()
                .contentType(type)
                .contentLength(image.sizeBytes())
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePrivate())
                // Never the uploaded file's own name.
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename("map." + type.getSubtype()).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(image.resource());
    }

    @Operation(summary = "Rename a map and set or clear its location (OWNER/DM)")
    @PutMapping("/{mapId}")
    public CampaignMapResponse update(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @Valid @RequestBody UpdateCampaignMapRequest request,
            Authentication authentication
    ) {
        return mapService.update(mapId, request, access(campaignId, authentication));
    }

    @Operation(summary = "Set the map's square grid: size, place, scale, snapping (OWNER/DM)")
    @PutMapping("/{mapId}/grid")
    public CampaignMapResponse setGrid(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @Valid @RequestBody MapGrid grid,
            Authentication authentication
    ) {
        return mapService.setGrid(mapId, grid, access(campaignId, authentication));
    }

    @Operation(summary = "Take the map's grid away (OWNER/DM)")
    @DeleteMapping("/{mapId}/grid")
    public CampaignMapResponse removeGrid(@PathVariable @PublicId(Campaign.class) Long campaignId, @PathVariable @PublicId(CampaignMap.class) Long mapId, Authentication authentication) {
        return mapService.setGrid(mapId, null, access(campaignId, authentication));
    }

    @Operation(summary = "Delete a map and its image (OWNER/DM)")
    @DeleteMapping("/{mapId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable @PublicId(Campaign.class) Long campaignId, @PathVariable @PublicId(CampaignMap.class) Long mapId, Authentication authentication) {
        User user = currentUser(authentication);
        mapService.delete(mapId, campaignService.getAccess(campaignId, user), user);
    }

    private CampaignAccess access(Long campaignId, Authentication authentication) {
        return campaignService.getAccess(campaignId, currentUser(authentication));
    }

    private User currentUser(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
