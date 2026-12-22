package com.seanfulton.MythKeeper.campaign.map.drawing;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.common.ratelimit.Limit;
import com.seanfulton.MythKeeper.common.ratelimit.RateLimited;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Map drawings", description = "Drawing on a map: GMs on any map, players on the one the table sees")
@RestController
@RequestMapping("/api/v1/campaigns/{campaignId}")
@RequiredArgsConstructor
public class MapDrawingController {

    private final MapDrawingService service;

    private final CampaignService campaigns;

    private final UserService users;

    @Operation(summary = "What is drawn on a map, as I may see it")
    @GetMapping("/maps/{mapId}/drawings")
    public MapDrawingsResponse list(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            Authentication authentication
    ) {
        User user = users.getUserEntityByUsername(authentication.getName());
        return service.list(mapId, campaigns.getAccess(campaignId, user), user);
    }

    @Operation(summary = "Draw lines and areas, or write a text")
    @PostMapping("/maps/{mapId}/drawings")
    @ResponseStatus(HttpStatus.CREATED)
    @RateLimited(Limit.DRAW)
    public DrawingChange add(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @Valid @RequestBody AddDrawingRequest request,
            Authentication authentication
    ) {
        User user = users.getUserEntityByUsername(authentication.getName());
        return service.add(mapId, request, campaigns.getAccess(campaignId, user), user);
    }

    @Operation(summary = "Rub out what is under the eraser (players: of their own)")
    @PostMapping("/maps/{mapId}/drawings/erase")
    @RateLimited(Limit.DRAW)
    public DrawingChange erase(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @Valid @RequestBody EraseDrawingsRequest request,
            Authentication authentication
    ) {
        User user = users.getUserEntityByUsername(authentication.getName());
        return service.erase(mapId, request, campaigns.getAccess(campaignId, user), user);
    }

    @Operation(summary = "Erase all of one person's drawings, or everyone's (players: their own)")
    @PostMapping("/maps/{mapId}/drawings/clear")
    @RateLimited(Limit.DRAW)
    public DrawingChange clear(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @Valid @RequestBody ClearDrawingsRequest request,
            Authentication authentication
    ) {
        User user = users.getUserEntityByUsername(authentication.getName());
        return service.clear(mapId, request, campaigns.getAccess(campaignId, user), user);
    }

    @Operation(summary = "Take back the last thing I drew or erased on this map")
    @PostMapping("/maps/{mapId}/drawings/undo")
    @RateLimited(Limit.DRAW)
    public DrawingChange undo(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            Authentication authentication
    ) {
        User user = users.getUserEntityByUsername(authentication.getName());
        return service.undo(mapId, campaigns.getAccess(campaignId, user), user);
    }

    @Operation(summary = "Do again what I undid last")
    @PostMapping("/maps/{mapId}/drawings/redo")
    @RateLimited(Limit.DRAW)
    public DrawingChange redo(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            Authentication authentication
    ) {
        User user = users.getUserEntityByUsername(authentication.getName());
        return service.redo(mapId, campaigns.getAccess(campaignId, user), user);
    }

    @Operation(summary = "Let players see what was drawn for the GMs alone (OWNER/DM)")
    @PostMapping("/maps/{mapId}/drawings/show")
    @RateLimited(Limit.DRAW)
    public DrawingChange show(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            Authentication authentication
    ) {
        User user = users.getUserEntityByUsername(authentication.getName());
        return service.show(mapId, campaigns.getAccess(campaignId, user), user);
    }

    @Operation(summary = "Let players draw, or stop them (OWNER/DM)")
    @PutMapping("/players-draw")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void letPlayersDraw(
            @PathVariable @PublicId(Campaign.class) Long campaignId,
            @Valid @RequestBody PlayersDrawRequest request,
            Authentication authentication
    ) {
        service.letPlayersDraw(request.allowed(), campaigns.getAccess(campaignId, users.getUserEntityByUsername(authentication.getName())));
    }
}
