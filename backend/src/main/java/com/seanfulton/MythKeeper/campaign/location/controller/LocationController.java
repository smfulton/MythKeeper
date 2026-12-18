package com.seanfulton.MythKeeper.campaign.location.controller;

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
import com.seanfulton.MythKeeper.campaign.location.dto.LocationRequest;
import com.seanfulton.MythKeeper.campaign.location.dto.LocationResponse;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.location.service.LocationService;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Locations", description = "Places in the campaign world, as a tree")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}/locations")
@RequiredArgsConstructor
public class LocationController {

    private final LocationService locationService;

    private final CampaignService campaignService;

    private final UserService userService;

    @GetMapping
    public List<LocationResponse> getLocations(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        return locationService.getLocations(access(campaignId, currentUser(authentication)));
    }

    @GetMapping("/{locationId}")
    public LocationResponse getLocation(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Location.class) Long locationId,
            Authentication authentication
    ) {
        return locationService.getLocation(locationId, access(campaignId, currentUser(authentication)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LocationResponse createLocation(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody LocationRequest request,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        return locationService.createLocation(request, access(campaignId, user), user);
    }

    @PutMapping("/{locationId}")
    public LocationResponse updateLocation(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Location.class) Long locationId,
            @Valid @RequestBody LocationRequest request,
            Authentication authentication
    ) {
        return locationService.updateLocation(locationId, request, access(campaignId, currentUser(authentication)));
    }

    @DeleteMapping("/{locationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLocation(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(Location.class) Long locationId,
            Authentication authentication
    ) {
        locationService.deleteLocation(locationId, access(campaignId, currentUser(authentication)));
    }

    private CampaignAccess access(Long campaignId, User user) {
        return campaignService.getAccess(campaignId, user);
    }

    private User currentUser(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
